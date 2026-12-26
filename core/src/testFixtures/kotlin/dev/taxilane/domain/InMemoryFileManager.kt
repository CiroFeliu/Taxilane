package dev.taxilane.domain

import dev.taxilane.domain.io.DirectoryListing
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.SymbolicLinksNotSupported
import dev.taxilane.domain.model.UnavailableReason
import java.io.IOException
import java.io.StringReader
import java.util.Properties

interface DirectorySeed {
    fun createDirectory(path: String)
}

class InMemoryFileManager(
    var symbolicLinksSupported: Boolean = true,
    var failWrites: Boolean = false,
    var failCopyFor: Set<String> = emptySet(),
) : FileManager, DirectorySeed {

    private sealed interface Node {
        val modified: Long
    }

    private data class Directory(override val modified: Long) : Node

    private data class File(val content: String, override val modified: Long) : Node

    private data class Link(val target: String, override val modified: Long) : Node

    private companion object {
        const val MAX_LINK_DEPTH = 40
    }

    private val nodes = sortedMapOf<String, Node>("/" to Directory(0))
    private var clock = 0L
    val unreadable = mutableSetOf<String>()
    val readOnly = mutableSetOf<String>()

    private fun tick(): Long = ++clock * 1000

    private fun normalize(path: String): String {
        val segments = ArrayDeque<String>()
        path.replace('\\', '/').split('/').forEach { segment ->
            when (segment) {
                "", "." -> Unit
                ".." -> segments.removeLastOrNull()
                else -> segments.addLast(segment)
            }
        }
        return "/" + segments.joinToString("/")
    }

    private fun parentOf(path: String): String = path.substringBeforeLast('/').ifEmpty { "/" }

    private fun childPath(parent: String, name: String): String = if (parent == "/") "/$name" else "$parent/$name"

    private fun isUnder(path: String, ancestor: String): Boolean = ancestor == "/" || path == ancestor || path.startsWith("$ancestor/")

    private fun segmentsOf(path: String): List<String> = normalize(path).removePrefix("/").split('/').filter { it.isNotEmpty() }

    private fun real(path: String, depth: Int = 0): String? =
        if (depth > MAX_LINK_DEPTH) {
            null
        } else {
            segmentsOf(path).fold<String, String?>("/") { resolved, segment -> resolved?.let { step(childPath(it, segment), depth) } }
        }

    private fun step(next: String, depth: Int): String? = when (val node = nodes[next]) {
        null -> null
        is Link -> real(linkTarget(next, node), depth + 1)
        else -> next
    }

    private fun linkTarget(link: String, node: Link): String =
        if (node.target.startsWith("/")) node.target else "${parentOf(link)}/${node.target}"

    private fun resolved(path: String): Node? = real(path)?.let { nodes[it] }

    private fun noFollow(path: String): Node? = real(parentOf(normalize(path)))?.let { nodes[childPath(it, normalize(path).substringAfterLast('/'))] }

    private fun noFollowPath(path: String): String? =
        real(parentOf(normalize(path)))?.let { childPath(it, normalize(path).substringAfterLast('/')) }

    private fun createDirectories(path: String) {
        var current = "/"
        segmentsOf(path).forEach { segment ->
            val next = childPath(current, segment)
            current = when (val node = nodes[next]) {
                null -> next.also { nodes[it] = Directory(tick()) }
                is Directory -> next
                is Link -> real(linkTarget(next, node))?.takeIf { nodes[it] is Directory } ?: throw IOException("$next is not a directory")
                is File -> throw IOException("$next is not a directory")
            }
        }
    }

    private fun place(path: String, node: Node) {
        createDirectories(parentOf(normalize(path)))
        val target = noFollowPath(path) ?: throw IOException("no parent for $path")
        if (nodes[target] is Directory) throw IOException("$path is a directory")
        nodes[target] = node
    }

    private fun children(directory: String): List<String> {
        val prefix = if (directory == "/") "/" else "$directory/"
        return nodes.keys.filter { it.startsWith(prefix) && it != directory && '/' !in it.removePrefix(prefix) }
    }

    override fun createDirectory(path: String) = createDirectories(path)

    override fun exists(path: String): Boolean = resolved(path) != null

    override fun unavailableReason(path: String): UnavailableReason? {
        val node = noFollow(path)
        return when {
            node == null -> UnavailableReason.Missing
            node is Link && resolved(path) == null -> UnavailableReason.BrokenLink(node.target)
            normalize(path) in unreadable -> UnavailableReason.Unreadable("permission denied")
            else -> null
        }
    }

    override fun isInside(root: String, path: String): Boolean {
        val realRoot = real(root) ?: return false
        val existing = nearestExisting(normalize(path))
        val realExisting = real(existing) ?: existing
        return isUnder(realExisting, realRoot)
    }

    override fun copy(source: String, destination: String) {
        if (source in failCopyFor) throw IOException("failed to copy $source")
        when (val node = resolved(source)) {
            is File -> place(destination, File(node.content, node.modified))
            is Directory -> place(destination, Directory(tick()))
            else -> throw IOException("$source does not exist")
        }
    }

    override fun createSymbolicLink(target: String, link: String) {
        if (!symbolicLinksSupported) throw SymbolicLinksNotSupported()
        createDirectories(parentOf(normalize(link)))
        noFollowPath(link)?.let { existing -> if (nodes[existing] !is Directory || children(existing).isEmpty()) nodes.remove(existing) }
        place(link, Link(target, tick()))
    }

    override fun isSymbolicLinkTo(link: String, target: String): Boolean =
        noFollow(link) is Link && real(link) != null && real(link) == real(target)

    override fun hasSameContent(first: String, second: String): Boolean {
        val a = resolved(first) as? File
        val b = resolved(second) as? File
        return a != null && b != null && a.content == b.content
    }

    override fun directorySize(path: String, excluding: Set<String>): Long {
        val root = real(path)?.takeIf { noFollow(path) !is Link } ?: return 0
        val excluded = excluding.mapNotNull { real(it) }.filter { it != root }
        return nodes.filterKeys { isUnder(it, root) && excluded.none { folder -> isUnder(it, folder) } }
            .values.filterIsInstance<File>().sumOf { it.content.toByteArray().size.toLong() }
    }

    override fun isDirectory(path: String): Boolean = resolved(path) is Directory

    override fun listTree(directory: String): DirectoryListing {
        val root = real(directory)?.takeIf { nodes[it] is Directory } ?: return DirectoryListing()
        val files = mutableListOf<String>()
        val links = mutableListOf<String>()
        val unreadableEntries = mutableListOf<String>()
        fun walk(folder: String) {
            children(folder).forEach { child ->
                val relative = child.removePrefix("$root/")
                when {
                    child in unreadable && nodes[child] is Directory -> unreadableEntries += relative
                    nodes[child] is Link -> links += relative
                    nodes[child] is File -> files += relative
                    else -> walk(child)
                }
            }
        }
        walk(root)
        return DirectoryListing(files, links, unreadableEntries)
    }

    override fun isSymbolicLink(path: String): Boolean = noFollow(path) is Link

    override fun deleteFile(path: String) {
        val target = noFollowPath(path) ?: return
        val node = nodes[target] ?: return
        if (node is Directory && children(target).isNotEmpty()) throw IOException("$path is not empty")
        nodes.remove(target)
    }

    override fun modificationStamps(path: String): List<Pair<String, Long>> {
        val root = noFollowPath(path)?.takeIf { it in nodes } ?: return emptyList()
        val walked = if (nodes[root] is Link) mapOf(root to nodes.getValue(root)) else nodes.filterKeys { isUnder(it, root) }
        return walked.map { (key, node) -> normalize(path) + key.removePrefix(root) to node.modified }
    }

    override fun readProperties(path: String): Map<String, String> {
        val file = resolved(path) as? File ?: return emptyMap()
        val properties = Properties().apply { load(StringReader(file.content)) }
        return properties.stringPropertyNames().associateWith(properties::getProperty)
    }

    override fun writeText(path: String, text: String) {
        if (failWrites) throw IOException("failed to write $path")
        place(path, File(text, tick()))
    }

    override fun writeTextThroughLink(path: String, text: String) {
        if (!canWriteThroughLink(path)) throw IOException("$path is read-only")
        writeText(real(path) ?: path, text)
    }

    override fun canWriteThroughLink(path: String): Boolean {
        val target = real(path) ?: return resolved(nearestExisting(parentOf(normalize(path)))) is Directory
        return target !in readOnly
    }

    private fun nearestExisting(path: String): String =
        generateSequence(path) { parentOf(it) }.first { it == "/" || noFollow(it) != null }

    override fun readText(path: String): String? =
        if (normalize(path) in unreadable) null else (resolved(path) as? File)?.content

    override fun lastModifiedMillis(path: String): Long? = resolved(path)?.modified

    override fun setLastModifiedMillis(path: String, millis: Long) {
        val target = real(path) ?: throw IOException("$path doesn't exist")
        nodes[target] = when (val node = nodes.getValue(target)) {
            is Directory -> node.copy(modified = millis)
            is File -> node.copy(modified = millis)
            is Link -> node.copy(modified = millis)
        }
    }

    override fun createTemporaryDirectory(prefix: String): String = "/tmp/$prefix${tick()}".also(::createDirectories)

    override fun deleteRecursively(path: String) {
        val target = noFollowPath(path) ?: return
        nodes.keys.filter { it == target || (nodes[target] is Directory && it.startsWith("$target/")) }.forEach { nodes.remove(it) }
    }

    override fun listNames(path: String): List<String>? {
        val folder = real(path)?.takeIf { nodes[it] is Directory && it !in unreadable } ?: return null
        return children(folder).map { it.substringAfterLast('/') }.sorted()
    }
}

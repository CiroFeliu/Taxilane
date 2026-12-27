package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.AgentFile
import dev.taxilane.domain.model.AgentFileFailure
import dev.taxilane.domain.model.AgentFileProblem
import dev.taxilane.domain.model.RepositoryFile
import dev.taxilane.domain.model.UnavailableReason
import dev.taxilane.domain.model.UserFile
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.normalizePath

internal class AgentFileEditor(private val fileManager: FileManager) {

    fun check(file: AgentFile) {
        problemOf(file)?.let { throw AgentFileFailure(it) }
    }

    fun linkTarget(file: AgentFile): String? = if (linkCandidates(file).any(fileManager::isSymbolicLink)) destination(file) else null

    fun write(file: AgentFile, text: String) {
        check(file)
        fileManager.writeTextThroughLink(file.path, text)
    }

    private fun problemOf(file: AgentFile): AgentFileProblem? {
        val path = file.path
        val broken = brokenLink(path)
        return when {
            broken != null -> broken
            file is RepositoryFile && !staysInside(file) -> AgentFileProblem.LeadsOutside(path, destination(file), file.workingTree)
            fileManager.exists(path) && fileManager.readText(path) == null -> AgentFileProblem.Unreadable(path)
            !fileManager.canWriteThroughLink(path) -> AgentFileProblem.NotWritable(destination(file))
            else -> null
        }
    }

    private fun brokenLink(path: String): AgentFileProblem.BrokenLink? =
        (sequenceOf(path) + foldersAbove(path)).map { it to fileManager.unavailableReason(it) }
            .dropWhile { (_, reason) -> reason == UnavailableReason.Missing }
            .take(1)
            .firstNotNullOfOrNull { (link, reason) -> (reason as? UnavailableReason.BrokenLink)?.let { AgentFileProblem.BrokenLink(link, it.target) } }

    fun staysInside(file: RepositoryFile): Boolean = fileManager.isInside(file.workingTree, file.path) && !entersAnotherTree(file)

    private fun entersAnotherTree(file: RepositoryFile): Boolean {
        val root = endOf(file.workingTree)
        val end = endOf(file.path)
        return GIT_ENTRY in end.removePrefix("$root/").split('/') ||
            foldersAbove(end).takeWhile { normalizePath(it) != root }.any { fileManager.exists(joinPath(it, GIT_ENTRY)) }
    }

    private fun linkCandidates(file: AgentFile): Sequence<String> = sequenceOf(file.path) + when (file) {
        is UserFile -> foldersAbove(file.path).take(1)
        is RepositoryFile -> foldersAbove(file.path).takeWhile { normalizePath(it) != normalizePath(file.workingTree) }
    }

    private fun destination(file: AgentFile): String = when (file) {
        is UserFile -> endOf(file.path)
        is RepositoryFile -> namedFrom(file.workingTree, endOf(file.path))
    }

    private fun namedFrom(workingTree: String, end: String): String {
        val root = endOf(workingTree)
        return if (end.startsWith("$root/")) joinPath(workingTree, end.removePrefix("$root/")) else end
    }

    private fun endOf(path: String): String =
        (sequenceOf(path) + foldersAbove(path)).firstNotNullOfOrNull { existing ->
            fileManager.realPath(existing)?.let { normalizePath(joinPath(normalizePath(it), path.removePrefix(existing).trimStart('/', '\\'))) }
        } ?: path
}

internal const val GIT_ENTRY = ".git"

internal fun foldersAbove(path: String): Sequence<String> = generateSequence(parentFolder(path), ::parentFolder)

private fun parentFolder(path: String): String? {
    val folder = path.trimEnd('/', '\\').dropLastWhile { it != '/' && it != '\\' }
    return folder.takeIf { it.isNotEmpty() }?.let(::folderPath)
}

internal fun folderPath(path: String): String {
    val trimmed = path.trimEnd('/', '\\')
    return if (trimmed.isEmpty() || trimmed.endsWith(':')) "$trimmed/" else trimmed
}

package dev.taxilane.domain.io

import dev.taxilane.domain.model.UnavailableReason

interface FileManager {

    fun exists(path: String): Boolean

    fun unavailableReason(path: String): UnavailableReason?

    fun isInside(root: String, path: String): Boolean

    fun realPath(path: String): String?

    fun copy(source: String, destination: String)

    fun createSymbolicLink(target: String, link: String)

    fun isSymbolicLinkTo(link: String, target: String): Boolean

    fun hasSameContent(first: String, second: String): Boolean

    fun directorySize(path: String, excluding: Set<String> = emptySet()): Long

    fun isDirectory(path: String): Boolean

    fun listTree(directory: String): DirectoryListing

    fun isSymbolicLink(path: String): Boolean

    fun deleteFile(path: String)

    fun modificationStamps(path: String): List<Pair<String, Long>>

    fun readProperties(path: String): Map<String, String>

    fun writeText(path: String, text: String)

    fun writeTextThroughLink(path: String, text: String)

    fun canWriteThroughLink(path: String): Boolean

    fun readText(path: String): String?

    fun lastModifiedMillis(path: String): Long?

    fun setLastModifiedMillis(path: String, millis: Long)

    fun createTemporaryDirectory(prefix: String): String

    fun deleteRecursively(path: String)

    fun listNames(path: String): List<String>?
}

data class DirectoryListing(
    val files: List<String> = emptyList(),
    val skippedLinks: List<String> = emptyList(),
    val unreadable: List<String> = emptyList(),
)

class SymbolicLinksNotSupported(cause: Throwable? = null) : Exception("Symbolic links aren't supported here", cause)

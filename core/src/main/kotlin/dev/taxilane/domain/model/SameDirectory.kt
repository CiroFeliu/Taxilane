package dev.taxilane.domain.model

import java.nio.file.Files
import java.nio.file.Path

internal fun sameDirectory(first: String, second: String): Boolean =
    resolvedPath(first).equals(resolvedPath(second), ignoreCase = CASE_INSENSITIVE_FILE_SYSTEM)

internal fun isInsideDirectory(directory: String, root: String): Boolean {
    val inner = normalizePath(directory)
    val outer = normalizePath(root)
    return inner.equals(outer, ignoreCase = CASE_INSENSITIVE_FILE_SYSTEM) ||
        inner.startsWith("$outer/", ignoreCase = CASE_INSENSITIVE_FILE_SYSTEM)
}

internal fun canonicalDirectory(path: String): String = resolvedPath(path)

internal fun canonicalPath(path: String): String = runCatching {
    val absolute = Path.of(path).toAbsolutePath().normalize()
    val existing = generateSequence(absolute) { it.parent }.first { Files.exists(it) }
    normalizePath(existing.toRealPath().resolve(existing.relativize(absolute)).toString())
}.getOrDefault(normalizePath(path))

internal fun canonicalKey(path: String): String = caseKey(canonicalPath(path), CASE_INSENSITIVE_FILE_SYSTEM)

internal fun caseKey(path: String, caseInsensitive: Boolean): String = if (caseInsensitive) path.lowercase() else path

internal fun resolveAgainst(directory: String, path: String): String = Path.of(directory).resolve(path).toString()

private fun resolvedPath(path: String): String =
    normalizePath(runCatching { Path.of(path).toRealPath().toString() }.getOrDefault(path))

internal fun isCaseInsensitiveFileSystem(osName: String): Boolean = osName.startsWith("Mac") || osName.startsWith("Windows")

internal val CASE_INSENSITIVE_FILE_SYSTEM = isCaseInsensitiveFileSystem(System.getProperty("os.name"))

internal fun normalizePath(path: String): String = path.replace('\\', '/').trimEnd('/')

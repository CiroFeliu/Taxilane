package dev.taxilane.domain.model

import java.nio.file.Files
import java.nio.file.Path

internal fun canonicalFileKey(path: String): String = runCatching {
    val file = Path.of(path).toAbsolutePath().normalize()
    canonicalKey(file.parent.toString()) + "/" + caseKey(file.fileName.toString(), CASE_INSENSITIVE_FILE_SYSTEM)
}.getOrDefault(canonicalKey(path))

internal fun folderIsGone(path: String): Boolean {
    val folder = Path.of(path)
    return Files.notExists(folder) && Files.exists(folder.resolve("..").normalize())
}

internal fun pathExists(path: String): Boolean = runCatching { !Files.notExists(Path.of(path)) }.getOrDefault(false)

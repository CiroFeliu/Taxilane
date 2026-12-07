package dev.taxilane.infrastructure

import java.nio.file.Files
import java.nio.file.Path

internal fun blockWithNonEmptyFolder(target: Path) {
    Files.createDirectories(target.resolve("blocks-the-move"))
}

internal fun temporaryFilesIn(folder: Path): List<String> =
    Files.list(folder).use { stream -> stream.map { it.fileName.toString() }.filter { it.endsWith(".tmp") }.toList() }

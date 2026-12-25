package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager

internal fun FileManager.deleteIfPossible(folder: String) {
    runCatching { deleteRecursively(folder) }
}

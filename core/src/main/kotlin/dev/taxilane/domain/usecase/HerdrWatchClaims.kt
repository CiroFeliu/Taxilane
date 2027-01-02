package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager

class HerdrWatchClaims(private val files: FileManager, private val folder: String) {

    fun claim(watched: String, sequence: Long): Boolean =
        !hasNewer(watched, sequence) && runCatching { files.writeText(file(watched), sequence.toString()) }.isSuccess

    fun hasNewer(watched: String, sequence: Long): Boolean = latest(watched).let { it != null && it > sequence }

    fun release(watched: String, sequence: Long): Boolean =
        latest(watched) == sequence && runCatching { files.deleteFile(file(watched)) }.isSuccess

    private fun latest(watched: String): Long? = files.readText(file(watched))?.let { it.trim().toLongOrNull() }

    private fun file(watched: String): String = "$folder/${watched.replace(UNSAFE, "_")}"
}

private val UNSAFE = Regex("[^A-Za-z0-9_.-]")

package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.HerdrSidebarLayout
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.runSuspendCatching

class HerdrSidebarColors(
    private val herdr: HerdrClient,
    private val files: FileManager,
    home: String,
    private val variable: (String) -> String?,
) {
    private val marker = joinPath(home, ".taxilane", MARKER)
    private val defaultConfig = joinPath(home, ".config", "herdr", "config.toml")

    suspend fun addOnce() {
        if (files.exists(marker)) return
        val path = variable(CONFIG_PATH_VARIABLE)?.takeIf { it.isNotBlank() } ?: defaultConfig
        val original = files.readText(path)
        val outcome = if (original.orEmpty().customizesSidebar()) SKIPPED else add(path, original)
        files.writeText(marker, outcome)
    }

    private suspend fun add(path: String, original: String?): String {
        val kept = original.orEmpty().trimEnd()
        val prefix = if (kept.isEmpty()) "" else "$kept\n\n"
        files.writeText(path, prefix + HerdrSidebarLayout.block + "\n")
        if (reload()) return ADDED
        if (original == null) files.deleteFile(path) else files.writeText(path, original)
        reload()
        return REJECTED
    }

    private suspend fun reload(): Boolean = runSuspendCatching { herdr.reloadConfig() }.getOrDefault(false)

    private fun String.customizesSidebar(): Boolean =
        lineSequence().map { it.trim() }.any { !it.startsWith("#") && "sidebar" in it }

    private companion object {
        const val MARKER = "herdr-sidebar-colors"
        const val CONFIG_PATH_VARIABLE = "HERDR_CONFIG_PATH"
        const val ADDED = "added"
        const val SKIPPED = "skipped"
        const val REJECTED = "rejected"
    }
}

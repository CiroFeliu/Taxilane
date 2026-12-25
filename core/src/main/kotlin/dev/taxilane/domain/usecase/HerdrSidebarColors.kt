package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.io.HerdrConfigSource
import dev.taxilane.domain.model.HerdrSidebarLayout
import dev.taxilane.domain.model.UnavailableReason
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.withTimeoutOrNull

class HerdrSidebarColors(
    private val herdr: HerdrClient,
    private val herdrConfig: HerdrConfigSource,
    private val files: FileManager,
    home: String,
) {
    private val marker = joinPath(home, ".taxilane", MARKER)

    suspend fun addOnce() {
        val path = herdrConfig.configPath()
        if (files.exists(marker) || (files.readText(path) == null && !isMissing(path))) return
        val asItIs = reload()
        val original = files.readText(path)
        if (asItIs == Reload.UNANSWERED || (original == null && !isMissing(path))) return
        val outcome = when {
            HerdrSidebarLayout.block in original.orEmpty() -> settle(path, asItIs) { withoutLayout(it) }
            original.orEmpty().customizesSidebar() -> SKIPPED
            else -> add(path, original)
        }
        if (outcome == null) files.deleteFile(marker) else files.writeText(marker, outcome)
    }

    private fun isMissing(path: String): Boolean = files.unavailableReason(path) == UnavailableReason.Missing

    private suspend fun add(path: String, original: String?): String? {
        val kept = original.orEmpty().trimEnd()
        val prefix = if (kept.isEmpty()) "" else "$kept\n\n"
        val added = prefix + HerdrSidebarLayout.block + "\n"
        files.writeTextThroughLink(path, added)
        return settle(path, reload()) { current -> if (current == added) original else withoutLayout(current) }
    }

    private suspend fun settle(path: String, reloaded: Reload, restored: (String) -> String?): String? {
        if (reloaded == Reload.APPLIED) return ADDED
        files.readText(path)?.let { current ->
            val text = restored(current)
            if (text == null) files.deleteFile(path) else files.writeTextThroughLink(path, text)
        }
        reload()
        return if (reloaded == Reload.REJECTED) REJECTED else null
    }

    private fun withoutLayout(text: String): String = text.replace(HerdrSidebarLayout.block + "\n", "").replace(HerdrSidebarLayout.block, "")

    private suspend fun reload(): Reload =
        when (runSuspendCatching { withTimeoutOrNull(TIMEOUT_MILLIS) { herdr.reloadConfig() } }.getOrNull()) {
            true -> Reload.APPLIED
            false -> Reload.REJECTED
            null -> Reload.UNANSWERED
        }

    private fun String.customizesSidebar(): Boolean =
        lineSequence().map { it.trim() }.any { !it.startsWith("#") && "sidebar" in it }

    private enum class Reload { APPLIED, REJECTED, UNANSWERED }

    private companion object {
        const val MARKER = "herdr-sidebar-colors"
        const val TIMEOUT_MILLIS = 5_000L
        const val ADDED = "added"
        const val SKIPPED = "skipped"
        const val REJECTED = "rejected"
    }
}

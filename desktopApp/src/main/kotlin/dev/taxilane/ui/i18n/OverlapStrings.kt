package dev.taxilane.ui.i18n

import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.OverlapSkipReason

interface OverlapStrings {
    fun markLabel(files: Int, worktree: String?, worktrees: Int, conflicts: Int, unknown: Int): String
    fun fileCount(count: Int): String
    fun alsoChangedIn(worktree: String): String
    val wouldConflict: String
    fun cantTell(reason: MergeForecast.Unknown): String
    fun moreFiles(count: Int): String
    fun unreadable(reason: String): String
    fun notCompared(reason: OverlapSkipReason, detail: String?): String
}

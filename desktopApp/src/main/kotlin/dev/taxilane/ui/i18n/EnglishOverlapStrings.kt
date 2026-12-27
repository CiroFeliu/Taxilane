package dev.taxilane.ui.i18n

import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.OverlapSkipReason

object EnglishOverlapStrings : OverlapStrings {
    override fun markLabel(files: Int, worktree: String?, worktrees: Int, conflicts: Int, unknown: Int) = listOfNotNull(
        "${if (files == 1) "1 file" else "$files files"} also changed in ${worktree ?: "$worktrees other worktrees"}",
        "$conflicts would conflict".takeIf { conflicts > 0 },
        "can't tell whether $unknown would conflict".takeIf { unknown > 0 },
    ).joinToString(" · ")

    override fun fileCount(count: Int) = if (count == 1) "1 shared file" else "$count shared files"
    override fun alsoChangedIn(worktree: String) = "Also changed in $worktree"
    override val wouldConflict = "Would conflict"
    override fun cantTell(reason: MergeForecast.Unknown) = "Can't tell if it would conflict: ${explained(reason)}"
    override fun moreFiles(count: Int) = "$count more; `taxilane overlap` lists them all"
    override fun unreadable(reason: String) = "Couldn't check for files shared with other worktrees: $reason"
    override fun notCompared(reason: OverlapSkipReason, detail: String?) =
        "Not compared with other worktrees: ${listOfNotNull(explained(reason), detail).joinToString(": ")}"

    private fun explained(reason: MergeForecast.Unknown) = when (reason) {
        is MergeForecast.GitTooOld -> "it needs Git ${reason.minimum} or later"
        is MergeForecast.MergeDriver -> "the merge driver ${reason.name} decides"
        MergeForecast.MovedOnOneSide -> "one of the worktrees moved or deleted it"
        is MergeForecast.Failed -> reason.detail
    }

    private fun explained(reason: OverlapSkipReason) = when (reason) {
        OverlapSkipReason.PRUNABLE -> "its folder is missing"
        OverlapSkipReason.NO_BASE -> "it has no base"
        OverlapSkipReason.READ_FAILED -> "its changes couldn't be read"
    }
}

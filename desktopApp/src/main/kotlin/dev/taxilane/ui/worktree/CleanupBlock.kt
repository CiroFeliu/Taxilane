package dev.taxilane.ui.worktree

import dev.taxilane.domain.usecase.GroupKept

sealed interface CleanupBlock {
    data object Running : CleanupBlock
    data object NothingToCleanUp : CleanupBlock
    data object NeedsReview : CleanupBlock
    data class KeptForRunningAgent(val worktrees: List<String>, val agents: List<String>) : CleanupBlock
    data class Kept(val kept: GroupKept) : CleanupBlock
}

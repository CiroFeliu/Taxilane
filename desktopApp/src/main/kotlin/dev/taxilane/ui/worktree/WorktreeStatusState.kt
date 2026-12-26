package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.WorktreeStatus

sealed interface WorktreeStatusState {
    data object Loading : WorktreeStatusState
    data class Loaded(val status: WorktreeStatus) : WorktreeStatusState
    data class Unavailable(val reason: Throwable) : WorktreeStatusState
}

package dev.taxilane.ui.worktree

import dev.taxilane.WorktreeUseCases
import dev.taxilane.domain.model.MainBranch
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeStatus
import dev.taxilane.domain.usecase.MergeLookup

internal suspend fun WorktreeUseCases.recordsMerge(worktree: Worktree, status: WorktreeStatus, mainBranch: MainBranch?, base: Result<MainBranch?>): Boolean =
    !status.isMerged && recordMergedPullRequest(MergeLookup(worktree, status, mainBranch, base.getOrNull())).getOrDefault(false)

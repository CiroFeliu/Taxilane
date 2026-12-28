package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.OverlapPair
import dev.taxilane.domain.model.OverlapWorktree
import dev.taxilane.domain.model.OverlappingFile
import dev.taxilane.domain.model.SharedFile
import dev.taxilane.domain.model.SharedWithWorktree
import dev.taxilane.domain.model.WorktreeOverlap

internal val overlapTask1 = OverlapWorktree("/home/dev/projects/TASK-1", "feature/TASK-1", "develop")
internal val overlapTask2 = OverlapWorktree("/home/dev/projects/TASK-2", "feature/TASK-2", "develop")
internal val overlapTask3 = OverlapWorktree("/home/dev/projects/TASK-3", "feature/TASK-3", "develop")

internal fun sharedWith(other: OverlapWorktree, vararg files: Pair<String, MergeForecast>) =
    SharedWithWorktree(other, files.map { (path, merge) -> SharedFile(path, merge) })

internal fun overlapOf(path: String, merge: MergeForecast = MergeForecast.Clean) = WorktreeOverlap(
    files = listOf(OverlappingFile(path, listOf(overlapTask1, overlapTask2), listOf(OverlapPair(overlapTask1, overlapTask2, merge)))),
    skipped = emptyList(),
)

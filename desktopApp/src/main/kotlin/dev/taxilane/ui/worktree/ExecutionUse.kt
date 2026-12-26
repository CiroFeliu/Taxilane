package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.Worktree
import dev.taxilane.ui.i18n.Strings
import java.time.Instant

internal fun usesExecution(items: List<ListItem>, board: WorktreeBoard, now: Instant, strings: Strings): Boolean =
    items.flatMap { it.rowEntries() }.any { (holder, worktree) -> !executionCellOf(board, holder, worktree, now, strings).isEmpty }

private fun ListItem.rowEntries(): List<Pair<ProjectWorktrees, Worktree>> = when (this) {
    is ListItem.StateRow -> listOf(entry.holder to entry.worktree)
    is ListItem.ChangeRow -> listOf(aliased.entry.holder to aliased.entry.worktree)
    is ListItem.ChangeChild -> listOf(aliased.entry.holder to aliased.entry.worktree)
    is ListItem.ActiveChange -> group.members.map { it.entry.holder to it.entry.worktree }
    is ListItem.WorktreeItem -> listOf(group.holder to worktree)
    else -> emptyList()
}

private fun executionCellOf(board: WorktreeBoard, holder: ProjectWorktrees, worktree: Worktree, now: Instant, strings: Strings): ExecutionCell =
    executionCell(
        agents = holder.agents.orEmpty()[worktree.path].orEmpty(),
        agentsReadAt = holder.agentsReadAt,
        now = now,
        desktopTurn = board.desktopTurn.rowTurn(worktree.path),
        emulator = holder.emulators[worktree.path],
        simulator = holder.simulators[worktree.path],
        headlessApp = holder.headlessApps[worktree.path],
        strings = strings,
    )

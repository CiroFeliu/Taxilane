package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.sessionKeys

internal fun ListItem.rowEntry(): WorktreeEntry? = when (this) {
    is ListItem.StateRow -> entry
    is ListItem.ChangeRow -> aliased.entry
    is ListItem.ChangeChild -> aliased.entry
    is ListItem.WorktreeItem -> WorktreeEntry(group.project, group.holder, worktree)
    else -> null
}

internal fun sessionLines(board: WorktreeBoard, row: ListItem, entry: WorktreeEntry): List<ListItem> {
    val agents = entry.holder.agents.orEmpty()[entry.worktree.path].orEmpty()
    if (agents.size < 2 || entry.worktree.path !in board.expandedSessions) return emptyList()
    val hasAlias = if (row is ListItem.StateRow) board.aliasOf(entry.project.id) != null else row !is ListItem.WorktreeItem
    val sessions = bySession(agents)
    return sessions.zip(sessionKeys(sessions)) { agent, key -> ListItem.SessionLine(entry, agent, hasAlias, "session:${row.key}:$key") }
}

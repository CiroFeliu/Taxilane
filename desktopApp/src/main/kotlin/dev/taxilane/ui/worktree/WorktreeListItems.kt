package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree

internal fun Any.isHeaderKey(): Boolean {
    val key = toString()
    return key == UNGROUPED_HEADER_KEY || HeaderKeyPrefixes.any(key::startsWith)
}

private val HeaderKeyPrefixes = listOf("header:", "state-header:", "change-header:")

private const val UNGROUPED_HEADER_KEY = "ungrouped-header"

internal sealed interface ListItem {
    val key: String

    data class Header(val group: WorktreeGroup) : ListItem {
        override val key = "header:${group.project.id}"
    }

    data class StateHeader(val group: StateGroup<StateItem>) : ListItem {
        override val key = "state-header:${group.kind}"
    }

    data class StateRow(val group: StateGroup<StateItem>, val entry: WorktreeEntry) : ListItem {
        val ref = entry.ref
        override val key = "state-row:${entry.project.id}:${entry.worktree.path}"
    }

    data class GroupState(val group: WorktreeGroup, val showsProjectName: Boolean = false) : ListItem {
        override val key = "state:${group.project.id}"
    }

    data class WorktreeItem(val group: WorktreeGroup, val worktree: Worktree) : ListItem {
        val ref = WorktreeRef(group.project.id, worktree.path)
        override val key = "worktree:${group.project.id}:${worktree.path}"
    }

    data class ChangeHeader(val group: ChangeGroup) : ListItem {
        override val key = "change-header:${group.branch}"
    }

    data class UngroupedHeader(val count: Int) : ListItem {
        override val key = UNGROUPED_HEADER_KEY
    }

    data class ChangeRow(val aliased: AliasedEntry) : ListItem {
        val ref = aliased.ref
        override val key = "change-row:${aliased.entry.project.id}:${aliased.entry.worktree.path}"
    }

    data class ActiveChange(val group: ChangeGroup, val expanded: Boolean) : ListItem {
        override val key = "active-change:${group.multirepoFolder}:${group.branch}"
    }

    data class ChangeChild(val aliased: AliasedEntry) : ListItem {
        val ref = aliased.ref
        override val key = "change-child:${aliased.entry.project.id}:${aliased.entry.worktree.path}"
    }

    data class SessionLine(val entry: WorktreeEntry, val agent: RunningAgent, val hasAlias: Boolean, override val key: String) : ListItem
}

internal fun listItems(board: WorktreeBoard): List<ListItem> =
    rowItems(board).flatMap { item -> listOf(item) + item.rowEntry()?.let { sessionLines(board, item, it) }.orEmpty() }

private fun rowItems(board: WorktreeBoard): List<ListItem> = when {
    board.isGroupedByChange -> changeListItems(board)
    board.isGroupedByState -> stateListItems(board)
    else -> projectListItems(board)
}

private fun changeListItems(board: WorktreeBoard): List<ListItem> {
    val notices = board.shownHolders
        .filter { it.holder.hasNotice || it.holder.loadState !is ProjectLoadState.Loaded }
        .map(::noticeItem)
    val view = board.changeView
    val groups = view.groups.flatMap { group ->
        listOf<ListItem>(ListItem.ChangeHeader(group)) + if (group.collapsed) emptyList() else group.entries.map(ListItem::ChangeRow)
    }
    val ungrouped = if (view.ungrouped.isEmpty()) {
        emptyList()
    } else {
        listOf<ListItem>(ListItem.UngroupedHeader(view.ungrouped.size)) + view.ungrouped.map(ListItem::ChangeRow)
    }
    return notices + groups + ungrouped
}

private fun stateListItems(board: WorktreeBoard): List<ListItem> {
    val notices = board.shownHolders.filter { it.holder.hasNotice }.map(::noticeItem)
    return notices + board.stateGroups.flatMap { group ->
        listOf<ListItem>(ListItem.StateHeader(group)) + if (group.collapsed) emptyList() else group.items.flatMap { stateRowItems(group, it) }
    }
}

private fun noticeItem(shown: ProjectHolder): ListItem =
    ListItem.GroupState(WorktreeGroup(shown.project, shown.holder, emptyList(), collapsed = false), showsProjectName = true)

private fun stateRowItems(group: StateGroup<StateItem>, item: StateItem): List<ListItem> = when (item) {
    is StateItem.Single -> listOf(ListItem.StateRow(group, item.entry))
    is StateItem.Change -> listOf<ListItem>(ListItem.ActiveChange(item.group, item.expanded)) +
        if (item.expanded) item.group.entries.map(ListItem::ChangeChild) else emptyList()
}

private fun projectListItems(board: WorktreeBoard): List<ListItem> = board.groups.flatMap { group ->
    buildList {
        if (!board.isFiltered) add(ListItem.Header(group))
        val holder = group.holder
        if (group.collapsed) {
            if (holder.hasNotice) add(ListItem.GroupState(group, showsProjectName = true))
            return@buildList
        }
        if (holder.hasGroupState) add(ListItem.GroupState(group))
        group.worktrees.forEach { add(ListItem.WorktreeItem(group, it)) }
    }
}

private val ProjectWorktrees.hasNotice: Boolean
    get() = loadState is ProjectLoadState.Failed || error != null || cleanupIssues != null || cleanupAgents.isUncheckedNoticeShown || herdrCloseFailures.isNotEmpty() || orcaCloseFailures.isNotEmpty() || herdrApp.closeFailures.isNotEmpty() ||
        headlessStopFailures.isNotEmpty() || resourceReleases.failures.isNotEmpty() ||
        keptBranchNotice != null

private val ProjectWorktrees.hasGroupState: Boolean
    get() = loadState !is ProjectLoadState.Loaded || hasNotice

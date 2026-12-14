package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.usecase.waitsForUser

internal fun List<RunningAgent>.herdrPaneToFocus(): Pair<String, String>? {
    val panes = mapNotNull { agent -> agent.herdrPaneId?.let { agent to it } }
    val (agent, pane) = panes.firstOrNull { it.first.waitsForUser } ?: panes.firstOrNull() ?: return null
    return agent.name to pane
}

internal fun List<RunningAgent>.herdrAppTerminalToFocus(): String? =
    agentFocusTarget(filter { it.runner() == RunnerId.HERDR_APP })?.herdrAppTerminal

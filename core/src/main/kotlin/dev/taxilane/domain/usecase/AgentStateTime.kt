package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.ClaudeSession
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.turn

internal fun RunningAgent.withTimeFrom(sessions: List<ClaudeSession>): RunningAgent {
    val shown = state?.turn
    if (shown == null || details.stateSince != null) return this
    val since = sessions.filter { it.turn == shown }.mapNotNull { it.statusUpdatedAt }.maxOrNull()
    return copy(details = details.copy(stateSince = since))
}

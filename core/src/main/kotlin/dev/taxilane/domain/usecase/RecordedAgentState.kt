package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.AgentSessionStore
import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.AgentState

private const val TRANSCRIPT_GRACE_MILLIS = 1_000L

internal fun AgentSessionStore.stateNow(record: AgentSessionRecord): AgentState {
    val stored = if (record.state == AgentState.BACKGROUND && !record.backgroundAgents) AgentState.DONE else record.state
    val path = record.transcriptPath
    if (stored == AgentState.WORKING || path == null) return stored
    return if (wentOn(path, stored, record.updatedAt + TRANSCRIPT_GRACE_MILLIS)) AgentState.WORKING else stored
}

private fun AgentSessionStore.wentOn(transcriptPath: String, stored: AgentState, limit: Long): Boolean {
    val writtenAt = transcriptWrittenAt(transcriptPath) ?: limit
    if (writtenAt <= limit) return false
    return stored == AgentState.BLOCKED || (conversationMovedAt(transcriptPath) ?: writtenAt) > limit
}

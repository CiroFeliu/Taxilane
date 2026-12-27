package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.HerdrAgent

private val ENDED_IN_HERDR = setOf(AgentState.DONE, AgentState.IDLE)

internal fun DetectedAgent.withRecordedState(record: AgentSessionRecord, state: AgentState): DetectedAgent = copy(
    agent = agent.copy(state = state, stateSource = AgentStateSource.CLAUDE_CODE),
    waitingSince = record.updatedAt.takeIf { state == AgentState.BACKGROUND },
)

internal fun DetectedAgent.waitEndedBy(pane: HerdrAgent): DetectedAgent =
    if (pane.state in ENDED_IN_HERDR) copy(waitingSince = null) else this

internal fun withSubagentWait(detected: DetectedAgent): DetectedAgent {
    val since = detected.waitingSince
    val agent = detected.agent
    if (since == null || detected.guessed || agent.state == AgentState.BLOCKED) return detected
    val details = if (agent.state == AgentState.WORKING) agent.details.copy(stateSince = since) else agent.details
    return detected.copy(agent = agent.copy(state = AgentState.BACKGROUND, details = details))
}

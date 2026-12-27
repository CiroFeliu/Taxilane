package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.RunningAgent

internal data class DetectedAgent(
    val agent: RunningAgent,
    val pid: Long? = null,
    val sessionId: String? = null,
    val known: Boolean = false,
    val guessed: Boolean = false,
    val waitingSince: Long? = null,
) {
    val inRunner: Boolean
        get() = agent.herdrPaneId != null || agent.herdrAppTerminal != null || agent.stateSource == AgentStateSource.ORCA
}

internal class SessionReport<T>(val name: String, val sessionId: String?, val state: AgentState?, val value: T)

private val URGENCY_ORDER = listOf(AgentState.IDLE, AgentState.BACKGROUND, AgentState.WORKING, AgentState.DONE, AgentState.BLOCKED)

internal fun urgencyOf(state: AgentState?): Int = URGENCY_ORDER.indexOf(state) + 1

internal fun <T> pairSessions(
    known: List<DetectedAgent>,
    reported: List<SessionReport<T>>,
    merge: (DetectedAgent, T) -> DetectedAgent,
    create: (T) -> DetectedAgent,
): List<DetectedAgent> {
    val agents = known.toMutableList()
    val paired = mutableSetOf<Int>()
    val left = reported.toMutableList()
    fun pair(index: Int, report: SessionReport<T>, guessed: Boolean) {
        val merged = merge(agents[index], report.value)
        agents[index] = if (guessed) merged.copy(guessed = true) else merged
        paired += index
        left -= report
    }
    agents.indices.forEach { index ->
        val sessionId = agents[index].sessionId ?: return@forEach
        left.firstOrNull { it.name == agents[index].agent.name && it.sessionId == sessionId }?.let { pair(index, it, guessed = false) }
    }
    val reportsByName = left.groupingBy { it.name }.eachCount()
    left.sortedByDescending { urgencyOf(it.state) }.forEach { report ->
        val free = agents.indices.filter { it !in paired && agents[it].agent.name == report.name }
        val index = free.sortedWith(compareBy<Int> { agents[it].inRunner }.thenByDescending { urgencyOf(agents[it].agent.state) }).firstOrNull()
        if (index != null) pair(index, report, guessed = free.size > 1 || reportsByName.getValue(report.name) > 1)
    }
    return agents + left.map { create(it.value) }
}

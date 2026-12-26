package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.sessionKeys
import dev.taxilane.domain.model.turn

internal class SessionTimes(private val now: () -> Long) {

    private data class Seen(val state: AgentState?, val reported: Long?, val since: Long?, val at: Long)

    private var seen = emptyMap<Pair<String, String>, Seen>()

    fun complete(agents: Map<String, List<RunningAgent>>): Map<String, List<RunningAgent>> {
        val at = now()
        val recent = seen.filterValues { at - it.at <= LONGEST_GAP_MILLIS }.toMutableMap()
        val completed = agents.mapValues { (path, running) ->
            running.zip(sessionKeys(running)) { agent, key ->
                val current = seenNow(agent, recent[path to key], at)
                recent[path to key] = current
                agent.copy(details = agent.details.copy(stateSince = current.since))
            }
        }
        seen = recent
        return completed
    }

    private fun seenNow(agent: RunningAgent, before: Seen?, at: Long): Seen {
        val reported = agent.details.stateSince
        val since = if (reported == null) countedSince(agent, before, at) else keptSince(agent, before, reported) ?: reported
        return Seen(agent.state, reported, since, at)
    }

    private fun countedSince(agent: RunningAgent, before: Seen?, at: Long): Long? {
        val turn = agent.state?.turn
        val turnBefore = before?.state?.turn
        return when {
            turn == null || turnBefore == null -> null
            turn == turnBefore -> before.since
            else -> at
        }
    }

    private fun keptSince(agent: RunningAgent, before: Seen?, reported: Long): Long? {
        if (before == null || before.state?.turn != agent.state?.turn) return null
        val backgroundEnded = before.state == AgentState.BACKGROUND && agent.state != AgentState.BACKGROUND
        return if (backgroundEnded || before.reported == reported) before.since else null
    }

    private companion object {
        const val LONGEST_GAP_MILLIS = 120_000L
    }
}

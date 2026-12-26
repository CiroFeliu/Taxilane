package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.ui.components.AgentIndicatorModel
import dev.taxilane.ui.i18n.Strings
import java.time.Instant

fun sessionFocusTarget(agent: RunningAgent): AgentFocusTarget? {
    val target = agentFocusTarget(listOf(agent))
    return if (target?.runner == RunnerId.ORCA) agent.details.orcaPane?.let { target.copy(orcaPane = it) } else target
}

fun sessionName(agent: RunningAgent): String = agent.details.title ?: displayName(agent.name)

fun distinctSessionName(agent: RunningAgent, among: List<RunningAgent>): String? =
    sessionName(agent).takeIf { among.size > 1 && !it.equals(agent.name, ignoreCase = true) }

data class AgentSessionLineModel(val indicator: AgentIndicatorModel, val name: String, val time: String?)

fun agentSessionLine(agent: RunningAgent, readAt: Instant?, now: Instant, strings: Strings): AgentSessionLineModel? =
    agentIndicator(listOf(agent), readAt, now, strings, clickToFocus = sessionFocusTarget(agent) != null)?.let { indicator ->
        AgentSessionLineModel(
            indicator = indicator,
            name = sessionName(agent),
            time = agent.details.stateSince?.let { compactRelativeTime(Instant.ofEpochMilli(it), now, strings) },
        )
    }

fun bySession(agents: List<RunningAgent>): List<RunningAgent> = byUrgency(agents.sortedBy { sessionName(it).lowercase() })

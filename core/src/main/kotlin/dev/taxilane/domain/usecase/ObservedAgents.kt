package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.AgentRunner
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.NotifiedWorktree
import dev.taxilane.domain.model.ObservedAgent
import dev.taxilane.domain.model.RunningAgent

fun observedAgents(worktrees: List<NotifiedWorktree>, detected: Map<String, List<RunningAgent>>): List<ObservedAgent> =
    worktrees.flatMap { worktree ->
        val agents = detected[worktree.worktreePath].orEmpty()
        agentIds(agents).zip(agents) { id, agent ->
            ObservedAgent(worktree, id, agentDisplayName(agent.name), agent.state, runnerOf(agent), agent.focusedInRunner)
        }
    }

fun agentDisplayName(name: String): String = name.take(1).uppercase() + name.drop(1)

private fun agentIds(agents: List<RunningAgent>): List<String> {
    val seen = mutableMapOf<String, Int>()
    return agents.map { agent ->
        val handle = if (agent.pid != null) "${agent.name}@${agent.pid}" else agent.herdrPaneId ?: agent.herdrAppTerminal ?: agent.name
        val count = seen.getOrDefault(handle, 0) + 1
        seen[handle] = count
        if (count == 1) handle else "$handle#$count"
    }
}

private fun runnerOf(agent: RunningAgent): AgentRunner? = when {
    agent.herdrPaneId != null -> AgentRunner.HERDR
    agent.stateSource == AgentStateSource.ORCA -> AgentRunner.ORCA
    agent.herdrAppTerminal != null -> AgentRunner.HERDR_APP
    else -> null
}

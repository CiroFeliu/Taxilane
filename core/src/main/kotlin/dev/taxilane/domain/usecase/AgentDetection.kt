package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.model.BackgroundShell
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.RunningAgentsUnchecked

internal typealias Detected = Map<String, List<DetectedAgent>>

@ConsistentCopyVisibility
data class AgentDetection internal constructor(
    val agents: Map<String, List<RunningAgent>>,
    internal val processes: AgentProcesses,
    val scanFailure: Throwable?,
) {
    val scanTimedOut: Boolean
        get() = scanFailure is CommandExecutionException.TimedOut

    val reported: Map<String, List<RunningAgent>>?
        get() = agents.takeUnless { scanFailure != null && it.isEmpty() }

    val worktreesInUse: Set<String>
        get() = agents.filterValues { running -> running.any { it.keepsWorktreeInUse } }.keys

    val unchecked: RunningAgentsUnchecked?
        get() = (scanFailure as? CommandExecutionException.TimedOut)?.let { RunningAgentsUnchecked(it.message) }

    companion object {
        val NONE = AgentDetection(emptyMap(), AgentProcesses(), null)

        fun of(agents: Map<String, List<RunningAgent>>, scanFailure: Throwable? = null) = AgentDetection(agents, AgentProcesses(), scanFailure)
    }
}

fun Result<AgentDetection>.orLast(last: AgentDetection): AgentDetection = getOrElse { last.copy(scanFailure = it) }

internal data class AgentProcesses(
    val agents: Detected = emptyMap(),
    val shells: Map<Long, List<BackgroundShell>> = emptyMap(),
) {
    val claudePids: Set<Long> get() = agents.values.flatten().mapNotNull { it.pid }.toSet()

    fun within(paths: Set<String>): AgentProcesses = copy(agents = agents.filterKeys { it in paths })

    fun stillRunning(running: List<Pair<String, String>>): AgentProcesses {
        val pids = running.map { it.first }.toSet()
        val names = running.map { it.second }.toSet()
        val alive = agents.mapValues { (_, detected) -> detected.filter { it.pid?.let { pid -> pid.toString() in pids } ?: (it.agent.name in names) } }
        return copy(agents = alive.filterValues { it.isNotEmpty() })
    }
}

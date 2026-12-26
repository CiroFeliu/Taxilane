package dev.taxilane.domain.model

data class AgentSessionDetails(
    val herdrTabId: String? = null,
    val terminalTitle: String? = null,
    val orcaPane: OrcaPane? = null,
    val stateSince: Long? = null,
    val guessed: Boolean = false,
    val title: String? = null,
)

data class OrcaPane(val workspace: OrcaWorkspace, val key: String)

enum class AgentTurn { WORKING, BLOCKED, ENDED }

val AgentState.turn: AgentTurn
    get() = when (this) {
        AgentState.WORKING -> AgentTurn.WORKING
        AgentState.BLOCKED -> AgentTurn.BLOCKED
        AgentState.DONE, AgentState.IDLE, AgentState.BACKGROUND -> AgentTurn.ENDED
    }

fun sessionKeys(agents: List<RunningAgent>): List<String> {
    val seen = mutableMapOf<String, Int>()
    return agents.map { agent -> "${agent.sessionKey}#${seen.merge(agent.sessionKey, 1, Int::plus)}" }
}

private val RunningAgent.sessionKey: String
    get() = herdrPaneId ?: herdrAppTerminal ?: details.orcaPane?.key ?: pid?.toString() ?: name

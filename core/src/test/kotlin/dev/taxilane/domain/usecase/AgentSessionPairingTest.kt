package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.RunningAgent
import kotlin.test.Test
import kotlin.test.assertEquals

class AgentSessionPairingTest {

    private fun known(state: AgentState?, pid: Long, sessionId: String? = null, name: String = "claude") =
        DetectedAgent(RunningAgent(name, state), pid, sessionId)

    private fun report(pane: String, state: AgentState?, sessionId: String? = null, name: String = "claude") =
        SessionReport(name, sessionId, state, pane)

    private fun pair(known: List<DetectedAgent>, reported: List<SessionReport<String>>) =
        pairSessions(known, reported, { agent, pane -> agent.copy(agent = agent.agent.copy(herdrPaneId = pane)) }) { pane ->
            DetectedAgent(RunningAgent("claude", herdrPaneId = pane))
        }.map { it.pid to it.agent.herdrPaneId }

    @Test
    fun `a session id match wins over urgency`() {
        val paired = pair(
            listOf(known(AgentState.BLOCKED, 1, "s-1"), known(null, 2, "s-2")),
            listOf(report("p1", AgentState.BLOCKED, "s-2"), report("p2", AgentState.WORKING, "s-1")),
        )

        assertEquals(listOf(1L to "p2", 2L to "p1"), paired)
    }

    @Test
    fun `without ids the most urgent report takes the most urgent process`() {
        val paired = pair(
            listOf(known(AgentState.WORKING, 1), known(AgentState.BLOCKED, 2)),
            listOf(report("p1", AgentState.WORKING), report("p2", AgentState.BLOCKED)),
        )

        assertEquals(listOf(1L to "p1", 2L to "p2"), paired)
    }

    @Test
    fun `ids that disagree still pair by urgency, while other names and extra reports stay apart`() {
        val paired = pair(
            listOf(known(null, 1, "s-1"), known(null, 2, name = "codex")),
            listOf(report("p1", AgentState.WORKING, "s-9"), report("p2", null)),
        )

        assertEquals(listOf(1L to "p1", 2L to null, null to "p2"), paired)
    }

    @Test
    fun `a session id of another agent's name doesn't match`() {
        val paired = pair(listOf(known(null, 1, "s-1", name = "codex")), listOf(report("p1", null, "s-1")))

        assertEquals(listOf(1L to null, null to "p1"), paired)
    }

    @Test
    fun `an agent a Herdr pane, a Herdr app terminal or Orca reports is in a runner`() {
        assertEquals(
            listOf(true, true, true, false),
            listOf(
                RunningAgent("claude", herdrPaneId = "w1:p1"),
                RunningAgent("claude", herdrAppTerminal = "t1"),
                RunningAgent("claude", stateSource = AgentStateSource.ORCA),
                RunningAgent("claude", stateSource = AgentStateSource.CLAUDE_CODE),
            ).map { DetectedAgent(it).inRunner },
        )
    }

    @Test
    fun `urgency orders unknown below idle`() {
        assertEquals(listOf(0, 1, 5), listOf(urgencyOf(null), urgencyOf(AgentState.IDLE), urgencyOf(AgentState.BLOCKED)))
    }
}

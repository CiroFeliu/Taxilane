package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.AgentRunner
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.NotificationItem
import dev.taxilane.domain.model.NotificationPolicy
import dev.taxilane.domain.model.NotificationPreferences
import dev.taxilane.domain.model.NotifiedWorktree
import dev.taxilane.domain.model.ObservedAgent
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.TrackerState
import kotlin.test.Test
import kotlin.test.assertEquals

class ObservedAgentsTest {
    private val login = NotifiedWorktree("api", "api", "/home/dev/projects/TASK-1", "feature/login")
    private val search = NotifiedWorktree("api", "api", "/home/dev/projects/TASK-2", "feature/search")

    @Test
    fun `each detected agent becomes an observation with its runner and focus`() {
        val detected = mapOf(
            login.worktreePath to listOf(
                RunningAgent("claude", AgentState.BLOCKED, herdrPaneId = "w1:p1", stateSource = AgentStateSource.HERDR, focusedInRunner = true),
                RunningAgent("codex", AgentState.WORKING, stateSource = AgentStateSource.ORCA),
                RunningAgent("pi", AgentState.DONE, stateSource = AgentStateSource.HERDR_APP, herdrAppTerminal = "t1"),
            ),
            search.worktreePath to listOf(RunningAgent("gemini", AgentState.DONE, stateSource = AgentStateSource.CLAUDE_CODE)),
            "/home/dev/elsewhere" to listOf(RunningAgent("claude", AgentState.WORKING)),
        )

        assertEquals(
            listOf(
                ObservedAgent(login, "w1:p1", "Claude", AgentState.BLOCKED, AgentRunner.HERDR, focused = true),
                ObservedAgent(login, "codex", "Codex", AgentState.WORKING, AgentRunner.ORCA),
                ObservedAgent(login, "t1", "Pi", AgentState.DONE, AgentRunner.HERDR_APP),
                ObservedAgent(search, "gemini", "Gemini", AgentState.DONE, null),
            ),
            observedAgents(listOf(login, search), detected),
        )
    }

    @Test
    fun `each session of a worktree has a key of its own`() {
        val detected = mapOf(
            login.worktreePath to listOf(
                RunningAgent("claude", AgentState.WORKING, "w1:p1", pid = 800),
                RunningAgent("claude", AgentState.BLOCKED, "w1:p2"),
                RunningAgent("claude", AgentState.DONE),
                RunningAgent("claude", AgentState.IDLE),
                RunningAgent("codex", AgentState.WORKING, stateSource = AgentStateSource.ORCA),
                RunningAgent("codex", AgentState.BLOCKED, stateSource = AgentStateSource.ORCA),
            ),
        )

        assertEquals(
            listOf("claude@800", "w1:p2", "claude", "claude#2", "codex", "codex#2"),
            observedAgents(listOf(login), detected).map { it.agentId },
        )
    }

    @Test
    fun `a second session that stops is notified while the first keeps working`() {
        val policy = NotificationPolicy(NotificationPreferences(blocked = true))
        fun observe(second: AgentState) = observedAgents(
            listOf(login),
            mapOf(login.worktreePath to listOf(RunningAgent("claude", AgentState.WORKING, "w1:p1"), RunningAgent("claude", second, "w1:p2"))),
        )
        val scope = setOf(login.worktreePath)
        val working = AgentNotificationTracker.advance(TrackerState(), observe(AgentState.WORKING), scope, 0, policy)
        val stopped = AgentNotificationTracker.advance(working.state, observe(AgentState.BLOCKED), scope, 1_000, policy)
        val confirmed = AgentNotificationTracker.advance(stopped.state, observe(AgentState.BLOCKED), scope, 1_000 + AgentNotificationTracker.GRACE_MILLIS, policy)

        assertEquals(listOf(NotificationItem(login, "Claude", AgentState.BLOCKED)), confirmed.notification?.items)
    }

    @Test
    fun `a worktree without agents observes nothing`() {
        assertEquals(emptyList(), observedAgents(listOf(login), emptyMap()))
    }
}

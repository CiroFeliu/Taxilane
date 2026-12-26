package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeClaudeSessionRegistry
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.model.AgentSessionDetails
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.ClaudeSession
import dev.taxilane.domain.model.ClaudeSessionStatus
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.OrcaAgent
import dev.taxilane.domain.model.OrcaPane
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DetectSessionDetailsTest {

    private val path = "/home/dev/projects/main-repo"
    private val workspace = OrcaWorkspace.Worktree(path)

    private suspend fun detect(
        pids: List<Long> = listOf(1),
        herdr: List<HerdrAgent> = emptyList(),
        orca: List<OrcaAgent> = emptyList(),
        sessions: List<ClaudeSession> = emptyList(),
    ): List<RunningAgent> {
        val processes = FakeShellCommandExecutor { command ->
            when {
                command.last() == "ppid=,command=" -> success(command)
                command.first() == "ps" -> success(command, stdout = pids.joinToString("\n") { "$it claude" })
                command.first() == "lsof" -> success(command, stdout = pids.joinToString("\n") { "p$it\ncclaude\nfcwd\nn$path" })
                else -> success(command)
            }
        }
        val reader = OrcaWorktreeReader(FakeOrcaClient(psRows = listOf(OrcaWorktree(path, false, orca))), userHome = "/home/dev")
        val useCase = DetectRunningAgentsUseCase(processes, FakeHerdrClient(agents = herdr), claudeSessions = FakeClaudeSessionRegistry(sessions), orca = reader)
        return useCase(listOf(AgentSearch(listOf("claude"), listOf(Worktree(path, "develop"))))).getOrThrow()[path].orEmpty()
    }

    private fun session(pid: Long, status: ClaudeSessionStatus?, at: Long?, id: String? = null) =
        ClaudeSession(pid, path, "main-repo-$pid", startedAt = 0, status = status, statusUpdatedAt = at, sessionId = id)

    @Test
    fun `a Herdr pane gives its tab and its terminal's title`() = runTest {
        val agent = detect(herdr = listOf(HerdrAgent("claude", AgentState.WORKING, path, "w1:p1", tabId = "w1:t1", terminalTitle = "Docs"))).single()

        assertEquals(AgentSessionDetails(herdrTabId = "w1:t1", terminalTitle = "Docs"), agent.details)
    }

    @Test
    fun `an Orca agent gives its pane and since when it is in its state`() = runTest {
        val orca = listOf(OrcaAgent("claude", AgentState.WORKING, paneKey = "t1:l1", stateStartedAt = 500))

        val expected = AgentSessionDetails(orcaPane = OrcaPane(workspace, "t1:l1"), stateSince = 500)
        assertEquals(expected, detect(orca = orca).single().details)
        assertEquals(expected, detect(pids = emptyList(), orca = orca).single().details)
    }

    @Test
    fun `an Orca agent without its pane or its state has no details`() = runTest {
        assertEquals(AgentSessionDetails(), detect(orca = listOf(OrcaAgent("claude", null))).single().details)
    }

    @Test
    fun `the registry's time counts when it agrees with the state shown`() = runTest {
        val pane = HerdrAgent("claude", AgentState.WORKING, path, "w1:p1")

        assertEquals(700, detect(herdr = listOf(pane), sessions = listOf(session(1, ClaudeSessionStatus.BUSY, 700))).single().details.stateSince)
        assertEquals(700, detect(sessions = listOf(session(1, ClaudeSessionStatus.WAITING, 700))).single().details.stateSince)
        assertEquals(9_000, detect(herdr = listOf(pane.copy(state = AgentState.IDLE)), sessions = listOf(session(1, ClaudeSessionStatus.IDLE, 9_000))).single().details.stateSince)
    }

    @Test
    fun `the registry's time is ignored when it disagrees or is missing`() = runTest {
        val blocked = listOf(HerdrAgent("claude", AgentState.BLOCKED, path, "w1:p1"))

        assertNull(detect(herdr = blocked, sessions = listOf(session(1, ClaudeSessionStatus.BUSY, 700))).single().details.stateSince)
        assertNull(detect(herdr = blocked, sessions = listOf(session(1, ClaudeSessionStatus.WAITING, null))).single().details.stateSince)
        assertNull(detect(herdr = blocked, sessions = listOf(session(1, null, 700))).single().details.stateSince)
    }

    @Test
    fun `a session with a command left running counts from the end of its turn`() = runTest {
        val done = listOf(HerdrAgent("claude", AgentState.DONE, path, "w1:p1"))
        val shell = listOf(session(1, ClaudeSessionStatus.SHELL, 700))

        assertEquals(700, detect(herdr = done, sessions = shell).single().details.stateSince)
        assertNull(detect(herdr = done.map { it.copy(state = AgentState.WORKING) }, sessions = shell).single().details.stateSince)
        assertNull(detect(sessions = shell).single().state)
    }

    @Test
    fun `an agent without a state takes no time`() {
        assertNull(RunningAgent("claude").withTimeFrom(listOf(session(1, null, 700))).details.stateSince)
    }

    @Test
    fun `Orca's own time wins over the registry's`() = runTest {
        val orca = listOf(OrcaAgent("claude", AgentState.WORKING, paneKey = "t1:l1", stateStartedAt = 500))

        assertEquals(500, detect(orca = orca, sessions = listOf(session(1, ClaudeSessionStatus.BUSY, 700))).single().details.stateSince)
    }

    @Test
    fun `sessions matched only by urgency are marked and take no time from their process`() = runTest {
        val orca = listOf(OrcaAgent("claude", AgentState.WORKING, paneKey = "t1:l1"), OrcaAgent("claude", AgentState.WORKING, paneKey = "t2:l2"))
        val sessions = listOf(session(1, ClaudeSessionStatus.BUSY, 700), session(2, ClaudeSessionStatus.BUSY, 800))

        val agents = detect(listOf(1, 2), orca = orca, sessions = sessions)

        assertTrue(agents.size == 2 && agents.all { it.details.guessed && it.details.stateSince == null })
    }
}

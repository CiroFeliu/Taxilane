package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeAgentSessionStore
import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.BackgroundShell
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.HerdrAppTerminal
import dev.taxilane.domain.model.OrcaAgent
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DetectWaitingForSubagentTest {

    private val task = Worktree(path = "/home/dev/projects/TASK-1", branch = "feature/TASK-1")
    private val shell = "500 /bin/zsh -c source /home/dev/.claude/shell-snapshots/snapshot-zsh-1-a.sh && eval './gradlew test' < /dev/null"
    private val waiting = AgentSessionRecord("s1", "claude", AgentState.BACKGROUND, 10_000L, "/t.jsonl", 500L, backgroundAgents = true)

    private fun executor(pids: List<Long>, children: String) = FakeShellCommandExecutor { command ->
        when {
            command.first() == "lsof" -> success(command, stdout = pids.joinToString("\n") { "p$it\ncclaude\nfcwd\nn${task.path}" })
            command.last() == "pid=,comm=" -> success(command, stdout = pids.joinToString("\n") { "$it claude" })
            command.last() == "ppid=,command=" -> success(command, stdout = children)
            else -> success(command)
        }
    }

    private inner class Scene {
        var records = listOf(waiting)
        var herdr = emptyList<HerdrAgent>()
        var orca: AgentState? = null
        var app: AgentState? = null
        var pids = listOf(500L)
        var children = ""
        var transcripts = emptyMap<String, Long>()
        var conversations = emptyMap<String, Long>()

        fun store() = FakeAgentSessionStore(mapOf(task.path to records)).also {
            it.transcripts = transcripts
            it.conversations = conversations
        }

        fun orcaReader() = orca?.let { state ->
            val row = OrcaWorktree(task.path, false, listOf(OrcaAgent("claude", state, stateStartedAt = 2_000L)))
            OrcaWorktreeReader(FakeOrcaClient(psRows = listOf(row)), userHome = "/home/dev", now = { 1_000L }, canonical = { it })
        }

        fun appReader() = app?.let { state ->
            val terminal = HerdrAppTerminal("t1", task.path, state, shownAs = "TASK-1", agent = "claude")
            HerdrAppAgentReader(FakeHerdrAppClient(terminals = listOf(terminal))) { 1_000L }
        }
    }

    private suspend fun detectAll(prepare: Scene.() -> Unit = {}): List<RunningAgent> {
        val scene = Scene().apply(prepare)
        val detect = DetectRunningAgentsUseCase(
            executor(scene.pids, scene.children),
            herdr = FakeHerdrClient(agents = scene.herdr),
            sessionStore = scene.store(),
            now = { 20_000L },
            hasGitEntry = { false },
            orca = scene.orcaReader(),
            canonical = { it },
            herdrApp = scene.appReader(),
        )
        return detect(listOf(AgentSearch(listOf("claude"), listOf(task)))).getOrThrow().getValue(task.path)
    }

    private fun inHerdr(state: AgentState, session: String? = "s1", pane: String = "w1:p1") =
        HerdrAgent("claude", state, task.path, pane, sessionId = session)

    @Test
    fun `a session waiting for a subagent outside any runner is in background`() = runTest {
        val agent = detectAll().single()

        assertEquals(AgentState.BACKGROUND, agent.state)
        assertEquals(AgentStateSource.CLAUDE_CODE, agent.stateSource)
        assertEquals(emptyList(), agent.backgroundShells)
    }

    @Test
    fun `Herdr's working doesn't hide the wait, and its blocked, done and idle end it`() = runTest {
        val states = listOf(AgentState.WORKING, AgentState.BLOCKED, AgentState.DONE, AgentState.IDLE)

        val shown = states.associateWith { state -> detectAll { herdr = listOf(inHerdr(state)) }.single().state }

        val expected = mapOf(
            AgentState.WORKING to AgentState.BACKGROUND,
            AgentState.BLOCKED to AgentState.BLOCKED,
            AgentState.DONE to AgentState.DONE,
            AgentState.IDLE to AgentState.IDLE,
        )
        assertEquals(expected, shown)
    }

    @Test
    fun `Orca and the Herdr app only replace the wait when the agent is blocked`() = runTest {
        val states = listOf(AgentState.WORKING, AgentState.DONE, AgentState.BLOCKED)

        assertEquals(listOf(AgentState.BACKGROUND, AgentState.BACKGROUND, AgentState.BLOCKED), states.map { state -> detectAll { orca = state }.single().state })
        assertEquals(listOf(AgentState.BACKGROUND, AgentState.BACKGROUND, AgentState.BLOCKED), states.map { state -> detectAll { app = state }.single().state })
    }

    @Test
    fun `a session paired by guess is left as its runner says`() = runTest {
        val other = waiting.copy(sessionId = "s2", pid = 600L)

        val agents = detectAll {
            records = listOf(waiting, other)
            herdr = listOf(inHerdr(AgentState.WORKING, session = null), inHerdr(AgentState.WORKING, session = null, pane = "w1:p2"))
            pids = listOf(500L, 600L)
        }

        assertEquals(listOf(AgentState.WORKING, AgentState.WORKING), agents.map { it.state })
    }

    @Test
    fun `a record without its process gives the wait to the agent of the worktree`() = runTest {
        assertEquals(AgentState.BACKGROUND, detectAll {
            records = listOf(waiting.copy(pid = null))
            orca = AgentState.DONE
        }.single().state)
    }

    @Test
    fun `only the conversation ends the wait`() = runTest {
        val summary = detectAll {
            transcripts = mapOf("/t.jsonl" to 15_000L)
            conversations = mapOf("/t.jsonl" to 9_900L)
        }
        val turn = detectAll {
            transcripts = mapOf("/t.jsonl" to 15_000L)
            conversations = mapOf("/t.jsonl" to 15_000L)
        }

        assertEquals(AgentState.BACKGROUND, summary.single().state)
        assertEquals(AgentState.WORKING, turn.single().state)
    }

    @Test
    fun `a session waiting for a subagent and a command lists the command`() = runTest {
        val alone = detectAll { children = shell }.single()
        val inHerdr = detectAll {
            children = shell
            herdr = listOf(inHerdr(AgentState.WORKING))
        }.single()

        assertEquals(AgentState.BACKGROUND to listOf(BackgroundShell("./gradlew test")), alone.state to alone.backgroundShells)
        assertEquals(AgentState.BACKGROUND to listOf(BackgroundShell("./gradlew test")), inHerdr.state to inHerdr.backgroundShells)
    }

    @Test
    fun `Herdr's idle ends the wait although another runner reports the session too`() = runTest {
        val states = listOf(AgentState.DONE, AgentState.WORKING)

        val shown = states.map { state ->
            detectAll {
                herdr = listOf(inHerdr(AgentState.IDLE))
                orca = state
            }.single().state
        }

        assertEquals(states, shown)
    }

    @Test
    fun `the wait counts from the end of the turn, not from when the runner saw it start`() = runTest {
        assertEquals(10_000L, detectAll { orca = AgentState.WORKING }.single().details.stateSince)
        assertEquals(2_000L, detectAll { orca = AgentState.DONE }.single().details.stateSince)
        assertEquals(2_000L, detectAll { orca = AgentState.BLOCKED }.single().details.stateSince)
    }
}

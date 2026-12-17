package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeAgentSessionStore
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.OrcaAgent
import dev.taxilane.domain.model.AgentActivity
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakeClaudeSessionRegistry
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.ClaudeSession
import dev.taxilane.domain.model.ClaudeSessionRef
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DetectParallelSessionsTest {

    private val main = Worktree(path = "/home/dev/projects/main-repo", branch = "develop", isMain = true)
    private val task = Worktree(path = "/home/dev/projects/TASK-1", branch = "feature/TASK-1")
    private val worktrees = listOf(main, task)

    private fun processes(path: String, vararg pids: Long, name: String = "claude", children: String = "") = FakeShellCommandExecutor { command ->
        when {
            command.last() == "ppid=,command=" -> success(command, stdout = children)
            command.first() == "ps" -> success(command, stdout = pids.joinToString("\n") { "$it $name" })
            command.first() == "lsof" -> success(command, stdout = pids.joinToString("\n") { "p$it\nc$name\nfcwd\nn$path" })
            else -> success(command)
        }
    }

    private fun pane(id: String, state: AgentState?, sessionId: String? = null, path: String = main.path) =
        HerdrAgent("claude", state, path, id, sessionId = sessionId)

    private fun record(id: String, state: AgentState, pid: Long?) = AgentSessionRecord(id, "claude", state, 10_000L, null, pid)

    private fun known(vararg pids: Long) = FakeClaudeSessionRegistry(pids.map { ClaudeSession(it, main.path, null) })

    private suspend fun detectWithPids(useCase: DetectRunningAgentsUseCase) = useCase(listOf(AgentSearch(listOf("claude"), worktrees))).getOrThrow()

    private suspend fun detect(useCase: DetectRunningAgentsUseCase) = detectWithPids(useCase).withoutPids()

    @Test
    fun `six Claude panes in one checkout are six agents`() = runTest {
        val panes = (1..5).map { pane("w1:p$it", AgentState.WORKING) } + pane("w1:p6", AgentState.BLOCKED)

        val agents = detect(DetectRunningAgentsUseCase(processes(main.path, 1, 2, 3, 4, 5, 6), FakeHerdrClient(agents = panes)))

        val found = agents.getValue(main.path)
        assertEquals(6, found.size)
        assertEquals((1..6).map { "w1:p$it" }.toSet(), found.map { it.herdrPaneId }.toSet())
        assertEquals(listOf(AgentState.BLOCKED) + List(5) { AgentState.WORKING }, found.map { it.state }.sortedByDescending { it == AgentState.BLOCKED })
    }

    @Test
    fun `two Claude processes with their own hook records are two agents with their own states`() = runTest {
        val store = FakeAgentSessionStore(mapOf(main.path to listOf(record("s1", AgentState.BLOCKED, 1), record("s2", AgentState.WORKING, 2))))

        val agents = detect(DetectRunningAgentsUseCase(processes(main.path, 1, 2), sessionStore = store, now = { 20_000L }))

        assertEquals(
            setOf(
                RunningAgent("claude", AgentState.BLOCKED, stateSource = AgentStateSource.CLAUDE_CODE),
                RunningAgent("claude", AgentState.WORKING, stateSource = AgentStateSource.CLAUDE_CODE),
            ),
            agents.getValue(main.path).toSet(),
        )
        assertEquals(2, agents.getValue(main.path).size)
    }

    @Test
    fun `a pane is matched to its process by session id`() = runTest {
        val registry = FakeClaudeSessionRegistry(
            listOf(
                ClaudeSession(800, main.path, "main-repo", sessionId = "s-1"),
                ClaudeSession(900, main.path, "main-repo-2", sessionId = "s-2"),
            ),
        )
        val herdr = FakeHerdrClient(agents = listOf(pane("w1:p2", AgentState.BLOCKED, "s-2"), pane("w1:p1", AgentState.WORKING, "s-1")))

        val agents = detect(DetectRunningAgentsUseCase(processes(main.path, 800, 900), herdr, claudeSessions = registry))

        val blocked = agents.getValue(main.path).single { it.state == AgentState.BLOCKED }
        assertEquals("w1:p2", blocked.herdrPaneId)
        assertEquals(listOf(ClaudeSessionRef("main-repo-2", 900)), blocked.sessions)
        val working = agents.getValue(main.path).single { it.state == AgentState.WORKING }
        assertEquals(listOf(ClaudeSessionRef("main-repo", 800)), working.sessions)
    }

    @Test
    fun `a Claude outside the runner is an agent of its own with its own state`() = runTest {
        val store = FakeAgentSessionStore(mapOf(main.path to listOf(record("s1", AgentState.WORKING, 1), record("s2", AgentState.DONE, 2))))
        val herdr = FakeHerdrClient(agents = listOf(pane("w1:p1", AgentState.BLOCKED, "s1")))

        val agents = detect(DetectRunningAgentsUseCase(processes(main.path, 1, 2), herdr, store, now = { 20_000L }))

        assertEquals(
            setOf(
                RunningAgent("claude", AgentState.BLOCKED, "w1:p1", AgentStateSource.HERDR),
                RunningAgent("claude", AgentState.DONE, stateSource = AgentStateSource.CLAUDE_CODE),
            ),
            agents.getValue(main.path).toSet(),
        )
    }

    @Test
    fun `an agent other than Claude with several processes counts once`() = runTest {
        val agents = detect(DetectRunningAgentsUseCase(processes(task.path, 1, 2, name = "codex")))

        assertEquals(listOf(RunningAgent("codex")), agents[task.path])
    }

    @Test
    fun `the most urgent of the records without a process is given to one Claude without its own`() = runTest {
        val store = FakeAgentSessionStore(mapOf(main.path to listOf(record("a", AgentState.WORKING, null), record("b", AgentState.BLOCKED, null), record("c", AgentState.DONE, null))))

        val agents = detect(DetectRunningAgentsUseCase(processes(main.path, 1, 2), sessionStore = store, now = { 20_000L }, claudeSessions = known(1, 2)))

        assertEquals(listOf(AgentState.BLOCKED, null), agents.getValue(main.path).map { it.state })
    }

    @Test
    fun `a registry session whose folder is outside every worktree names no process`() = runTest {
        val registry = FakeClaudeSessionRegistry(listOf(ClaudeSession(1, "/home/dev/elsewhere", "elsewhere", sessionId = "s-1")))

        val agents = detect(DetectRunningAgentsUseCase(processes(main.path, 1), claudeSessions = registry))

        assertEquals(listOf(RunningAgent("claude")), agents[main.path])
    }

    @Test
    fun `a record without its process gives its state to the Claude without a record of its own`() = runTest {
        val store = FakeAgentSessionStore(mapOf(main.path to listOf(record("s1", AgentState.WORKING, 1), record("old", AgentState.BLOCKED, null))))

        val agents = detect(DetectRunningAgentsUseCase(processes(main.path, 1, 2), sessionStore = store, now = { 20_000L }))

        assertEquals(setOf(AgentState.WORKING, AgentState.BLOCKED), agents.getValue(main.path).map { it.state }.toSet())
    }

    @Test
    fun `a record without its process is ignored when every Claude has its own`() = runTest {
        val store = FakeAgentSessionStore(mapOf(main.path to listOf(record("s1", AgentState.WORKING, 1), record("old", AgentState.BLOCKED, null))))

        val agents = detect(DetectRunningAgentsUseCase(processes(main.path, 1), sessionStore = store, now = { 20_000L }))

        assertEquals(listOf(AgentState.WORKING), agents.getValue(main.path).map { it.state })
    }

    @Test
    fun `each Claude agent carries its process`() = runTest {
        val agents = detectWithPids(DetectRunningAgentsUseCase(processes(main.path, 1, 2), claudeSessions = known(1, 2)))

        assertEquals(listOf(1L, 2L), agents.getValue(main.path).map { it.pid })
    }

    @Test
    fun `Claude processes neither the hooks nor the registry know of count once`() = runTest {
        val agents = detect(DetectRunningAgentsUseCase(processes(main.path, 1, 2, 3), claudeSessions = known(1)))

        assertEquals(2, agents.getValue(main.path).size)
    }

    @Test
    fun `Orca's agent goes to the process Herdr doesn't report`() = runTest {
        val activity = AgentActivity(prompt = "A")
        val orca = FakeOrcaClient(psRows = listOf(OrcaWorktree(main.path, false, listOf(OrcaAgent("claude", AgentState.WORKING, activity)))))
        val useCase = DetectRunningAgentsUseCase(
            processes(main.path, 1, 2),
            FakeHerdrClient(agents = listOf(pane("w1:p1", AgentState.BLOCKED))),
            claudeSessions = known(1, 2),
            orca = OrcaWorktreeReader(orca, userHome = "/home/dev", now = { 1_000L }, canonical = { it }),
            canonical = { it },
        )

        val orcaAgent = detectWithPids(useCase).getValue(main.path).single { it.activity == activity }

        assertEquals(null to 2L, orcaAgent.herdrPaneId to orcaAgent.pid)
    }

    @Test
    fun `a pane paired by guess doesn't take its process's background shells`() = runTest {
        val shell = "2 /bin/zsh -c source /home/dev/.claude/shell-snapshots/snapshot-zsh-1-a.sh && eval './gradlew test' < /dev/null"
        val herdr = FakeHerdrClient(agents = listOf(pane("w1:p1", AgentState.DONE), pane("w1:p2", AgentState.DONE)))

        val agents = detect(DetectRunningAgentsUseCase(processes(main.path, 1, 2, children = shell), herdr, claudeSessions = known(1, 2)))

        assertEquals(listOf(AgentState.DONE, AgentState.DONE), agents.getValue(main.path).map { it.state })
    }
}

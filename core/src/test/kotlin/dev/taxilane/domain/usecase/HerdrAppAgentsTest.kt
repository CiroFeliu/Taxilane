package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.HerdrAppTerminal
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HerdrAppAgentsTest {

    private val task = Worktree(path = "/home/dev/projects/TASK-1", branch = "feature/TASK-1")
    private val other = Worktree(path = "/home/dev/projects/TASK-2", branch = "feature/TASK-2")
    private val worktrees = listOf(task, other)

    private fun terminal(address: String, folder: String, state: AgentState?, agent: String? = "claude", shownAs: String? = "TASK / 1") =
        HerdrAppTerminal(address, folder, state, shownAs, agent)

    private fun processes(vararg rows: Pair<String, String>): FakeShellCommandExecutor {
        val ps = rows.mapIndexed { index, (name, _) -> "  ${300 + index} $name" }.joinToString("\n")
        val lsof = rows.mapIndexed { index, (name, cwd) -> "p${300 + index}\nc$name\nfcwd\nn$cwd" }.joinToString("\n")
        return FakeShellCommandExecutor { command -> if (command.first() == "ps") success(command, ps) else success(command, lsof) }
    }

    private fun detect(app: HerdrAppClient, executor: FakeShellCommandExecutor = processes(), clock: () -> Long = { 1_000L }, canonical: (String) -> String = { it }) =
        DetectRunningAgentsUseCase(executor, herdrApp = HerdrAppAgentReader(app, clock), canonical = canonical)

    @Test
    fun `a blocked agent in the app makes its worktree need you, with the app as its source`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(terminal("t1", "${task.path}/app", AgentState.BLOCKED)))

        val agents = detect(app)(listOf(AgentSearch(listOf("claude"), worktrees))).getOrThrow().withoutPids()

        assertEquals(listOf(RunningAgent("claude", AgentState.BLOCKED, stateSource = AgentStateSource.HERDR_APP, herdrAppTerminal = "t1")), agents[task.path])
        assertEquals(null, agents[other.path])
    }

    @Test
    fun `each app terminal is an agent, the most urgent one updating the running process`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(terminal("t1", task.path, AgentState.WORKING), terminal("t2", task.path, AgentState.DONE), terminal("t3", task.path, AgentState.IDLE, agent = null)),
        )

        val agents = detect(app, processes("claude" to task.path))(listOf(AgentSearch(listOf("claude"), worktrees))).getOrThrow().withoutPids()

        assertEquals(
            listOf(
                RunningAgent("claude", AgentState.DONE, stateSource = AgentStateSource.HERDR_APP, herdrAppTerminal = "t2"),
                RunningAgent("claude", AgentState.WORKING, stateSource = AgentStateSource.HERDR_APP, herdrAppTerminal = "t1"),
                RunningAgent("agent", AgentState.IDLE, stateSource = AgentStateSource.HERDR_APP, herdrAppTerminal = "t3"),
            ),
            agents[task.path],
        )
    }

    @Test
    fun `a Herdr state more urgent than the app's keeps its own source`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(terminal("t1", task.path, AgentState.WORKING)))
        val herdr = FakeHerdrClient(agents = listOf(HerdrAgent("claude", AgentState.BLOCKED, task.path, "w1:p1")))

        val agents = DetectRunningAgentsUseCase(processes("claude" to task.path), herdr = herdr, herdrApp = HerdrAppAgentReader(app) { 1_000L }, canonical = { it })(
            listOf(AgentSearch(listOf("claude"), worktrees)),
        ).getOrThrow().withoutPids()

        assertEquals(AgentState.BLOCKED, agents[task.path]?.single()?.state)
        assertEquals(AgentStateSource.HERDR, agents[task.path]?.single()?.stateSource)
        assertEquals("t1", agents[task.path]?.single()?.herdrAppTerminal)
    }

    @Test
    fun `a process agent with no app terminal keeps its own state`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(terminal("t1", other.path, AgentState.IDLE)))

        val agents = detect(app, processes("claude" to task.path))(listOf(AgentSearch(listOf("claude"), worktrees))).getOrThrow().withoutPids()

        assertEquals(listOf(RunningAgent("claude")), agents[task.path])
        assertEquals(listOf(RunningAgent("claude", AgentState.IDLE, stateSource = AgentStateSource.HERDR_APP, herdrAppTerminal = "t1")), agents[other.path])
    }

    @Test
    fun `terminals are matched to worktrees through their canonical folder`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(terminal("t1", "/private/home/dev/projects/TASK-1", AgentState.WORKING)))

        val agents = detect(app, canonical = { "/private" + it.removePrefix("/private") })(listOf(AgentSearch(listOf("claude"), worktrees))).getOrThrow().withoutPids()

        assertEquals(AgentState.WORKING, agents[task.path]?.single()?.state)
    }

    @Test
    fun `terminals elsewhere, hidden from the app or without a status are ignored`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(
                terminal("t1", "/home/dev/elsewhere", AgentState.BLOCKED),
                terminal("t2", task.path, AgentState.BLOCKED, shownAs = null),
                terminal("t3", task.path, null),
            ),
        )

        val agents = detect(app)(listOf(AgentSearch(listOf("claude"), worktrees))).getOrThrow().withoutPids()

        assertTrue(agents.isEmpty())
    }

    @Test
    fun `nothing is read when the core isn't running or the app isn't installed`() = runTest {
        val stopped = FakeHerdrAppClient(coreRunning = false, terminals = listOf(terminal("t1", task.path, AgentState.BLOCKED)))
        val missing = FakeHerdrAppClient(installed = false, terminals = listOf(terminal("t1", task.path, AgentState.BLOCKED)))

        assertTrue(detect(stopped)(listOf(AgentSearch(listOf("claude"), worktrees))).getOrThrow().withoutPids().isEmpty())
        assertTrue(detect(missing)(listOf(AgentSearch(listOf("claude"), worktrees))).getOrThrow().withoutPids().isEmpty())
        assertEquals(0, stopped.terminalReads)
        assertEquals(listOf("coreRunning"), stopped.events)
        assertTrue(missing.events.isEmpty())
    }

    @Test
    fun `a failed read is not tried again for 30 seconds`() = runTest {
        var clock = 1_000L
        val app = FakeHerdrAppClient(terminals = listOf(terminal("t1", task.path, AgentState.BLOCKED)), readFailure = HerdrAppError.CommandFailed(listOf("hc"), "boom"))
        val reader = HerdrAppAgentReader(app) { clock }

        assertTrue(reader.read().isEmpty())
        app.readFailure = null
        clock += 29_000
        assertTrue(reader.read().isEmpty())
        assertEquals(1, app.terminalReads)
        clock += 1_000
        assertEquals(1, reader.read().size)
    }

    @Test
    fun `a read that hangs gives up and backs off`() = runTest {
        var clock = 1_000L
        val hanging = object : HerdrAppClient by FakeHerdrAppClient() {
            override suspend fun terminals(): List<HerdrAppTerminal> = awaitCancellation()
        }
        val reader = HerdrAppAgentReader(hanging) { clock }

        assertTrue(reader.read().isEmpty())
        clock += 1_000
        assertTrue(reader.read().isEmpty())
    }

    @Test
    fun `cancelling a read cancels it`() = runTest {
        val hanging = object : HerdrAppClient by FakeHerdrAppClient() {
            override suspend fun terminals(): List<HerdrAppTerminal> = awaitCancellation()
        }
        val job = launch { HerdrAppAgentReader(hanging).read() }
        testScheduler.runCurrent()

        job.cancel()
        job.join()

        assertTrue(job.isCancelled)
    }

    @Test
    fun `an exact search leaves app terminals of folders below it alone`() = runTest {
        val parent = "/home/dev/projects/parent"
        val app = FakeHerdrAppClient(terminals = listOf(terminal("t1", "$parent/api", AgentState.BLOCKED), terminal("t2", parent, AgentState.WORKING)))

        val agents = detect(app)(listOf(AgentSearch.multirepoFolder(parent, "claude"))).getOrThrow().withoutPids()

        assertEquals(listOf(RunningAgent("claude", AgentState.WORKING, stateSource = AgentStateSource.HERDR_APP, herdrAppTerminal = "t2")), agents[parent])
    }

    @Test
    fun `two agents in two terminals of one worktree each carry their own terminal`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(terminal("t1", task.path, AgentState.WORKING), terminal("t2", task.path, AgentState.BLOCKED, agent = "codex")),
        )

        val agents = detect(app, processes("claude" to task.path))(listOf(AgentSearch(listOf("claude"), worktrees))).getOrThrow().withoutPids()

        assertEquals(
            listOf(
                RunningAgent("claude", AgentState.WORKING, stateSource = AgentStateSource.HERDR_APP, herdrAppTerminal = "t1"),
                RunningAgent("codex", AgentState.BLOCKED, stateSource = AgentStateSource.HERDR_APP, herdrAppTerminal = "t2"),
            ),
            agents[task.path],
        )
    }

    @Test
    fun `two terminals of the same agent are two agents, each pointing at its own`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(terminal("t1", task.path, AgentState.WORKING, agent = "codex"), terminal("t2", task.path, AgentState.BLOCKED, agent = "codex")),
        )

        val agents = detect(app)(listOf(AgentSearch(listOf("claude"), worktrees))).getOrThrow().withoutPids()

        assertEquals(listOf("t1" to AgentState.WORKING, "t2" to AgentState.BLOCKED), agents[task.path]?.map { it.herdrAppTerminal to it.state })
    }
}

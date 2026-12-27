package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeClaudeSessionRegistry
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeProcessEnvironmentReader
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.io.AgentRunner
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.ClaudeSession
import dev.taxilane.domain.model.GroupWorktree
import dev.taxilane.domain.model.HerdrAppSpace
import dev.taxilane.domain.model.HerdrAppTerminal
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.OrcaTerminal
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunnerClosed
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.RunnerOutcome
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeGroup
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class OpenInAppsWithoutFocusTest {

    private val repository = "/home/dev/projects/main-repo"
    private val task = Worktree(path = "/home/dev/projects/worktrees/TASK-8", branch = "feature/TASK-8")
    private val other = Worktree(path = "/home/dev/projects/worktrees/other/TASK-8", branch = "feature/TASK-8")
    private val product = "/home/dev/projects/product"
    private val claude = AgentLaunchConfig(name = "Claude", agentCommand = "claude", useHeadroom = false)
    private val config = ProjectConfig(
        baseRepositoryPath = repository,
        worktreesRoot = "/home/dev/projects/worktrees",
        secretFiles = emptyList(),
        agentLaunchConfig = claude,
    )
    private val group = WorktreeGroup("feature/TASK-8", listOf(GroupWorktree("app", config, task), GroupWorktree("api", config, other)))
    private val multirepo = Multirepo(product, MultirepoDeclaration(), localAgent = claude)
    private val gitExecutor = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?) =
            FakeShellCommandExecutor.success(command, "$repository/.git/worktrees/TASK-8\n$repository/.git\n")
    }
    private val resolveEnvironment = ResolveWorktreeEnvironmentUseCase(
        gitExecutor, FakeRepositoryProvisioningSource(), FakeEnvironmentStateStore(), FakePortProbe(), trust = FakeRepositoryTrust(approvesEverything = true),
    )

    private fun herdrApp(app: FakeHerdrAppClient): AgentRunner = HerdrAppAgentRunner(
        app,
        resolveEnvironment,
        herdrAppLauncher(
            app,
            usesPowerShell = false,
            inside = { path, root -> path == root || path.startsWith("$root/") },
            takesFocus = false,
        ),
    )

    private fun orca(
        client: FakeOrcaClient,
        naming: ClaudeSessionNaming = ClaudeSessionNaming(),
        emulator: String? = null,
        simulator: String? = null,
        physicalDevice: String? = null,
    ): AgentRunner = OrcaAgentRunner(
        client,
        resolveEnvironment,
        orcaLauncher(client, naming, samePath = { first, second -> first == second }, takesFocus = false),
        usesPowerShell = false,
        devices = OrcaDeviceLookups(
            runningEmulator = { _, _ -> emulator },
            runningSimulator = { _, _ -> simulator },
            heldPhysicalDevice = { physicalDevice },
        ),
    )

    private suspend fun AgentRunner.open(newSession: Boolean = false): RunnerOpening = openWorktree(config, task, claude, newSession).getOrThrow()

    private fun assertFocusUntouched(app: FakeHerdrAppClient) {
        assertTrue(app.focusRequests.none { it }, app.focusRequests.toString())
        assertTrue(app.focused.isEmpty())
        assertEquals(0, app.windowStarts)
    }

    private fun assertFocusUntouched(client: FakeOrcaClient) {
        assertTrue(client.created.none { it.focus }, client.created.toString())
        assertTrue(client.attachFocusRequests.none { it }, client.attachFocusRequests.toString())
        assertTrue(client.switched.isEmpty())
        assertEquals(0, client.raised)
        assertEquals(0, client.starts)
    }

    private fun liveInApp(folder: String) = HerdrAppTerminal("t7", folder, AgentState.WORKING, "TASK-8 / 1", "claude")

    private fun orcaWithAgent(folder: String = task.path) = FakeOrcaClient(
        terminals = mapOf(folder to listOf(OrcaTerminal("term_1", folder))),
        agents = mapOf("term_1" to "claude"),
    )

    @Test
    fun `a worktree opens in the Herdr app in the background`() = runTest {
        val app = FakeHerdrAppClient()

        assertEquals(RunnerOutcome.OPENED, herdrApp(app).open().outcome)

        assertEquals("space", app.launched.single().kind)
        assertFocusUntouched(app)
    }

    @Test
    fun `an open space without an agent gets one in a background tab`() = runTest {
        val app = FakeHerdrAppClient(spaces = listOf(HerdrAppSpace("sp1", "TASK-8", task.path, emptyList())))

        assertEquals(RunnerOutcome.STARTED_AGENT, herdrApp(app).open().outcome)

        assertEquals("tab", app.launched.single().kind)
        assertFocusUntouched(app)
    }

    @Test
    fun `a live agent in the Herdr app is only reported`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(liveInApp(task.path)))

        assertEquals(RunnerOpening(RunnerId.HERDR_APP, RunnerOutcome.ALREADY_OPEN, "t7", "claude"), herdrApp(app).open())

        assertTrue(app.launched.isEmpty())
        assertFocusUntouched(app)
    }

    @Test
    fun `another session in the Herdr app starts in the background`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(liveInApp(task.path)),
            spaces = listOf(HerdrAppSpace("sp1", "TASK-8", task.path, listOf("t7"))),
        )

        assertEquals(RunnerOutcome.STARTED_AGENT, herdrApp(app).open(newSession = true).outcome)

        assertFocusUntouched(app)
    }

    @Test
    fun `a group opens in the Herdr app in the background`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(liveInApp(task.path)))

        val openings = herdrApp(app).openGroup(group).getOrThrow()

        assertEquals(listOf(RunnerOutcome.ALREADY_OPEN, RunnerOutcome.OPENED), openings.map { it.result.getOrThrow().outcome })
        assertFocusUntouched(app)
    }

    @Test
    fun `the multirepo's agent opens in the Herdr app in the background`() = runTest {
        val cases = listOf(
            FakeHerdrAppClient() to RunnerOutcome.OPENED,
            FakeHerdrAppClient(terminals = listOf(liveInApp(product))) to RunnerOutcome.ALREADY_OPEN,
        )
        cases.forEach { (app, outcome) ->
            assertEquals(outcome, herdrApp(app).openMultirepoAgent(multirepo).getOrThrow().outcome)
            assertFocusUntouched(app)
        }
    }

    @Test
    fun `a closed Herdr app isn't started and nothing opens`() = runTest {
        val app = FakeHerdrAppClient(windowRunning = false)
        val runner = herdrApp(app)

        val failures = listOf(runner.openWorktree(config, task, claude), runner.openGroup(group), runner.openMultirepoAgent(multirepo)).map { it.exceptionOrNull() }

        assertEquals(List(3) { RunnerId.HERDR_APP }, failures.map { assertIs<RunnerClosed>(it).runner })
        assertEquals("The Herdr app is closed, and opening it would take the focus. Open it and try again, or leave --no-focus out", failures.first()?.message)
        assertTrue(app.launched.isEmpty())
        assertFocusUntouched(app)
    }

    @Test
    fun `a worktree opens in Orca in the background`() = runTest {
        val client = FakeOrcaClient()

        assertEquals(RunnerOutcome.STARTED_AGENT, orca(client).open().outcome)

        assertEquals(task.path, client.created.single().worktreePath)
        assertFocusUntouched(client)
    }

    @Test
    fun `a live agent in Orca is only reported`() = runTest {
        val client = orcaWithAgent()

        assertEquals(RunnerOpening(RunnerId.ORCA, RunnerOutcome.ALREADY_OPEN, "term_1", "claude"), orca(client).open())

        assertTrue(client.created.isEmpty())
        assertFocusUntouched(client)
    }

    @Test
    fun `a live Claude that Orca doesn't report is only reported`() = runTest {
        val client = FakeOrcaClient(terminals = mapOf(task.path to listOf(OrcaTerminal("term_lost", task.path))))
        val naming = ClaudeSessionNaming(
            FakeClaudeSessionRegistry(listOf(ClaudeSession(42, task.path, "main-repo-task-8"))),
            isClaudeProcessAlive = { true },
            processEnvironment = FakeProcessEnvironmentReader(mapOf(42L to mapOf("ORCA_TERMINAL_HANDLE" to "term_lost"))),
        )

        assertEquals(
            RunnerOpening(RunnerId.ORCA, RunnerOutcome.ALREADY_OPEN, "term_lost", "claude", "main-repo-task-8"),
            orca(client, naming).open(),
        )

        assertTrue(client.created.isEmpty())
        assertFocusUntouched(client)
    }

    @Test
    fun `another session in Orca starts in the background`() = runTest {
        val client = orcaWithAgent()

        assertEquals(RunnerOutcome.STARTED_AGENT, orca(client).open(newSession = true).outcome)

        assertFocusUntouched(client)
    }

    @Test
    fun `the worktree's device is attached in Orca without its tab coming to the front`() = runTest {
        val emulator = FakeOrcaClient()
        val simulator = FakeOrcaClient()
        val physical = FakeOrcaClient()

        assertEquals("emulator-5556", orca(emulator, emulator = "emulator-5556").open().emulator)
        assertEquals("SIM-UDID-1", orca(simulator, simulator = "SIM-UDID-1").open().simulator)
        assertEquals("PIXEL8", orca(physical, physicalDevice = "PIXEL8").open().physicalDevice)

        listOf(emulator, simulator, physical).forEach {
            assertEquals(listOf(false), it.attachFocusRequests)
            assertFocusUntouched(it)
        }
    }

    @Test
    fun `the device is attached after the terminal, since Orca adds no emulator tab to a worktree without tabs`() = runTest {
        val client = FakeOrcaClient()

        orca(client, emulator = "emulator-5556").open()

        assertEquals(listOf("create:${task.path}", "attach:${task.path}:emulator-5556"), client.events)
    }

    @Test
    fun `a live agent in Orca keeps the device its view shows`() = runTest {
        val client = orcaWithAgent()

        val opening = orca(client, emulator = "emulator-5556").open()

        assertEquals(RunnerOpening(RunnerId.ORCA, RunnerOutcome.ALREADY_OPEN, "term_1", "claude"), opening)
        assertTrue(client.attachedEmulators.isEmpty())
        assertFocusUntouched(client)
    }

    @Test
    fun `a group opens in Orca in the background`() = runTest {
        val client = orcaWithAgent()

        val openings = orca(client).openGroup(group).getOrThrow()

        assertEquals(listOf(RunnerOutcome.ALREADY_OPEN, RunnerOutcome.STARTED_AGENT), openings.map { it.result.getOrThrow().outcome })
        assertFocusUntouched(client)
    }

    @Test
    fun `the multirepo's agent opens in Orca in the background`() = runTest {
        val workspace = listOf(OrcaWorktree(product, createdByOrca = false))
        val live = FakeOrcaClient(
            psRows = workspace,
            terminals = mapOf(product to listOf(OrcaTerminal("term_1", product))),
            agents = mapOf("term_1" to "claude"),
        )
        listOf(FakeOrcaClient(psRows = workspace) to RunnerOutcome.STARTED_AGENT, live to RunnerOutcome.ALREADY_OPEN).forEach { (client, outcome) ->
            assertEquals(outcome, orca(client).openMultirepoAgent(multirepo).getOrThrow().outcome)
            assertFocusUntouched(client)
        }
    }

    @Test
    fun `a closed Orca isn't started and nothing opens`() = runTest {
        val client = FakeOrcaClient(running = false)
        val runner = orca(client)

        val failures = listOf(runner.openWorktree(config, task, claude), runner.openGroup(group), runner.openMultirepoAgent(multirepo)).map { it.exceptionOrNull() }

        assertEquals(List(3) { RunnerId.ORCA }, failures.map { assertIs<RunnerClosed>(it).runner })
        assertEquals("Orca is closed, and opening it would take the focus. Open it and try again, or leave --no-focus out", failures.first()?.message)
        assertTrue(client.addedRepos.isEmpty())
        assertTrue(client.created.isEmpty())
        assertFocusUntouched(client)
    }
}

package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.HerdrAppSpace
import dev.taxilane.domain.model.HerdrAppTerminal
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.RunnerOutcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class OpenGroupInHerdrAppUseCaseTest {

    private val world = MultirepoTestWorld()
    private val appTask = "${world.worktreesRoot}/app/TASK-1"
    private val apiTask = "${world.worktreesRoot}/api/TASK-1"
    private val multirepo = Multirepo(world.folder, world.declaration, approved = true, localAgent = AgentLaunchConfig(agentCommand = "claude", useHeadroom = false))

    init {
        with(world.git) {
            world.app.worktree(appTask, "feature/TASK-1")
            world.api.worktree(apiTask, "feature/TASK-1")
        }
    }

    private val resolveEnvironment = ResolveWorktreeEnvironmentUseCase(
        world.git, FakeRepositoryProvisioningSource(), FakeEnvironmentStateStore(), FakePortProbe(), trust = FakeRepositoryTrust(approvesEverything = true),
    )

    private fun runner(app: FakeHerdrAppClient) = HerdrAppAgentRunner(
        app,
        resolveEnvironment,
        HerdrAppAgentLauncher(app, usesPowerShell = false, inside = { path, root -> path == root || path.startsWith("$root/") }),
    )

    private suspend fun group() = DetectGroupsUseCase(world.git)(world.members()).groups.single()

    @Test
    fun `the runner is the Herdr app and installed with it`() {
        assertEquals(RunnerId.HERDR_APP, runner(FakeHerdrAppClient()).id)
        assertTrue(runner(FakeHerdrAppClient()).isInstalled())
        assertEquals(false, runner(FakeHerdrAppClient(installed = false)).isInstalled())
    }

    @Test
    fun `a group opens each worktree as its own space with its group session name`() = runTest {
        val app = FakeHerdrAppClient()

        val openings = runner(app).openGroup(group()).getOrThrow()

        assertEquals(listOf("app", "api"), openings.map { it.alias })
        assertEquals(listOf(appTask, apiTask), openings.map { it.path })
        assertTrue(openings.all { it.result.getOrThrow().outcome == RunnerOutcome.OPENED })
        assertEquals(listOf(appTask, apiTask), app.launched.map { it.folder })
        assertTrue(app.launched[0].argv.last().endsWith("-n app-task-1"))
        assertTrue(app.launched[1].argv.last().endsWith("-n api-task-1"))
    }

    @Test
    fun `a worktree whose agent doesn't start fails while the other still opens`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(HerdrAppTerminal("t1", appTask, AgentState.WORKING, "app / 1", "claude")),
            startsAgents = false,
        )

        val openings = runner(app).openGroup(group()).getOrThrow()

        assertEquals(RunnerOpening(RunnerId.HERDR_APP, RunnerOutcome.FOCUSED, "t1", "claude"), openings[0].result.getOrThrow())
        assertIs<HerdrAppError.AgentNotStarted>(openings[1].result.exceptionOrNull())
    }

    @Test
    fun `without the app the group fails once and opens nothing`() = runTest {
        val app = FakeHerdrAppClient(installed = false)

        assertIs<HerdrAppError.NotInstalled>(runner(app).openGroup(group()).exceptionOrNull())
        assertTrue(app.events.isEmpty())
    }

    @Test
    fun `a single worktree opens through the runner`() = runTest {
        val app = FakeHerdrAppClient()
        val member = group().worktrees.first()

        val opening = runner(app).openWorktree(member.config, member.worktree, member.config.agentLaunchConfig, newSession = false).getOrThrow()

        assertEquals(RunnerOutcome.OPENED, opening.outcome)
    }

    @Test
    fun `the multirepo agent opens as a space in the folder, or is focused when live`() = runTest {
        val app = FakeHerdrAppClient()

        val opening = runner(app).openMultirepoAgent(multirepo).getOrThrow()

        assertEquals(RunnerOutcome.OPENED, opening.outcome)
        assertEquals(world.folder, app.launched.single().folder)
        assertEquals(world.folder.substringAfterLast('/'), app.launched.single().target)

        val live = FakeHerdrAppClient(terminals = listOf(HerdrAppTerminal("t5", world.folder, AgentState.IDLE, "x / 1", "claude")))
        assertEquals(RunnerOutcome.FOCUSED, runner(live).openMultirepoAgent(multirepo).getOrThrow().outcome)
    }

    @Test
    fun `the multirepo agent ignores agents and spaces of the repositories inside its folder`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(HerdrAppTerminal("t6", "${world.folder}/api", AgentState.IDLE, "api / 1", "claude")),
            spaces = listOf(HerdrAppSpace("sp-api", "api", "${world.folder}/api", listOf("t6"))),
        )

        val opening = runner(app).openMultirepoAgent(multirepo).getOrThrow()

        assertEquals(RunnerOutcome.OPENED, opening.outcome)
        assertTrue(app.focused.isEmpty())
        assertEquals("space", app.launched.single().kind)
    }

    @Test
    fun `the multirepo agent fails when the app doesn't start`() = runTest {
        val app = FakeHerdrAppClient(windowRunning = false, startsWindow = false)

        assertIs<HerdrAppError.NotStarted>(runner(app).openMultirepoAgent(multirepo).exceptionOrNull())
    }

    @Test
    fun `the default launcher is built from the client`() {
        assertEquals(RunnerId.HERDR_APP, HerdrAppAgentRunner(FakeHerdrAppClient(), resolveEnvironment).id)
    }
}

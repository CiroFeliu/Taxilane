package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.EnvironmentDeclaration
import dev.taxilane.domain.model.GroupWorktree
import dev.taxilane.domain.model.HerdrOpening
import dev.taxilane.domain.model.HerdrOutcome
import dev.taxilane.domain.model.HerdrPane
import dev.taxilane.domain.model.HerdrShellDirectory
import dev.taxilane.domain.model.HerdrWorkspace
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeGroup
import dev.taxilane.domain.model.parseEnvironmentVariable
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenWithoutFocusTest {

    private val repository = "/home/dev/projects/main-repo"
    private val task = Worktree(path = "/home/dev/projects/worktrees/TASK-8", branch = "feature/TASK-8")
    private val product = "/home/dev/projects/product"
    private val claude = AgentLaunchConfig(name = "Claude", agentCommand = "claude", useHeadroom = false)
    private val config = ProjectConfig(
        baseRepositoryPath = repository,
        worktreesRoot = "/home/dev/projects/worktrees",
        secretFiles = emptyList(),
        agentLaunchConfig = claude,
    )
    private val gitExecutor = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?) =
            FakeShellCommandExecutor.success(command, "$repository/.git/worktrees/TASK-8\n$repository/.git\n")
    }

    private fun launcher(herdr: FakeHerdrClient, takesFocus: Boolean = false) =
        HerdrAgentLauncher(herdr, usesPowerShell = false, takesFocus = takesFocus)

    private fun environment(declared: Boolean): ResolveWorktreeEnvironmentUseCase {
        val variables = if (declared) listOf(parseEnvironmentVariable("PORT", "\${port}")) else emptyList()
        val source = FakeRepositoryProvisioningSource(byRepository = mapOf(repository to RepositoryProvisioning(environment = EnvironmentDeclaration(variables))))
        return ResolveWorktreeEnvironmentUseCase(gitExecutor, source, FakeEnvironmentStateStore(), FakePortProbe(), trust = FakeRepositoryTrust(approvesEverything = true))
    }

    private suspend fun open(herdr: FakeHerdrClient, declaresEnvironment: Boolean = true, newSession: Boolean = false, takesFocus: Boolean = false): HerdrOpening =
        OpenWorktreeInHerdrUseCase(config, herdr, environment(declaresEnvironment), launcher(herdr, takesFocus))(task, newSession = newSession).getOrThrow()

    private suspend fun openAgent(herdr: FakeHerdrClient): HerdrOpening =
        OpenMultirepoAgentInHerdrUseCase(herdr, launcher(herdr))(Multirepo(product, MultirepoDeclaration(), localAgent = claude)).getOrThrow()

    private fun assertFocusUntouched(herdr: FakeHerdrClient) {
        assertTrue(herdr.focusRequests.none { it }, herdr.focusRequests.toString())
        assertTrue(herdr.focusedAgents.isEmpty())
        assertTrue(herdr.focusedWorkspaces.isEmpty())
    }

    private fun workspace(vararg panes: HerdrPane, shells: Map<String, HerdrShellDirectory> = emptyMap(), busy: Set<String> = emptySet(), entered: Map<String, Int> = emptyMap()) =
        FakeHerdrClient(alreadyOpen = setOf(task.path), panes = panes.toList(), shellDirectories = shells, busyPanes = busy, focusedFromListing = entered)

    private val idle = HerdrPane("w1:p1", "w1", task.path)
    private val live = HerdrPane("w1:p3", "w1", task.path, agent = "claude", agentStatus = "working")

    @Test
    fun `a worktree that isn't open opens in the background`() = runTest {
        listOf(true to "w1:p2", false to "w1:p1").forEach { (declaresEnvironment, pane) ->
            val herdr = FakeHerdrClient()

            val opening = open(herdr, declaresEnvironment)

            assertEquals(HerdrOpening(HerdrOutcome.OPENED, pane, "Claude"), opening)
            assertEquals(listOf(pane), herdr.ran.map { it.first })
            assertFocusUntouched(herdr)
        }
    }

    @Test
    fun `an open workspace without an agent gets it in the background`() = runTest {
        val cases = listOf(
            workspace(idle) to "w1:p1",
            workspace(idle, busy = setOf("w1:p1")) to "w1:p2",
            workspace(idle, shells = mapOf("w1:p1" to HerdrShellDirectory.Lost)) to "w1:p2",
        )
        cases.forEach { (herdr, pane) ->
            assertEquals(HerdrOpening(HerdrOutcome.STARTED_AGENT, pane, "Claude"), open(herdr))
            assertFocusUntouched(herdr)
        }
    }

    @Test
    fun `a live agent is reported and nothing else happens`() = runTest {
        val herdr = workspace(idle, live)

        assertEquals(HerdrOpening(HerdrOutcome.ALREADY_OPEN, "w1:p3", "claude"), open(herdr))

        assertTrue(herdr.ran.isEmpty() && herdr.splits.isEmpty() && herdr.tabs.isEmpty())
        assertFocusUntouched(herdr)
    }

    @Test
    fun `another session opens its tab in the background`() = runTest {
        val herdr = workspace(live)

        assertEquals(HerdrOutcome.STARTED_AGENT, open(herdr, newSession = true).outcome)

        assertEquals(1, herdr.tabs.size)
        assertFocusUntouched(herdr)
    }

    @Test
    fun `the pane where the person is gets neither the command nor closed`() = runTest {
        listOf(emptyMap(), mapOf("w1:p1" to HerdrShellDirectory.Lost)).forEach { shells ->
            val herdr = workspace(idle.copy(focused = true), shells = shells)

            assertEquals(HerdrOpening(HerdrOutcome.STARTED_AGENT, "w1:p2", "Claude"), open(herdr))

            assertEquals(listOf("PORT" to "20000"), herdr.splits.single().environment)
            assertEquals(listOf("w1:p2"), herdr.ran.map { it.first })
            assertTrue(herdr.closed.isEmpty())
            assertFocusUntouched(herdr)
        }
    }

    @Test
    fun `a pane the person enters while the worktree opens gets neither the command nor closed`() = runTest {
        val lost = mapOf("w1:p1" to HerdrShellDirectory.Lost)
        val cases = listOf(
            FakeHerdrClient(focusedFromListing = mapOf("w1:p1" to 1)),
            workspace(idle, entered = mapOf("w1:p1" to 3)),
            workspace(idle, shells = lost, entered = mapOf("w1:p1" to 3)),
            workspace(idle, shells = lost, entered = mapOf("w1:p1" to 4)),
        )
        cases.forEach { herdr ->
            assertEquals("w1:p2", open(herdr).paneId)

            assertEquals(listOf("w1:p2"), herdr.ran.map { it.first })
            assertTrue(herdr.closed.isEmpty())
            assertFocusUntouched(herdr)
        }
    }

    @Test
    fun `the multirepo's pane the person enters while its agent opens isn't closed`() = runTest {
        val herdr = FakeHerdrClient(
            workspaces = listOf(HerdrWorkspace("w7", "product", worktreePath = null)),
            panes = listOf(HerdrPane("w7:p1", "w7", product)),
            shellDirectories = mapOf("w7:p1" to HerdrShellDirectory.Lost),
            focusedFromListing = mapOf("w7:p1" to 5),
        )

        assertEquals("w7:p2", openAgent(herdr).paneId)

        assertTrue(herdr.closed.isEmpty())
    }

    @Test
    fun `taking the focus still reuses the pane where the person is`() = runTest {
        val herdr = workspace(idle.copy(focused = true))

        assertEquals("w1:p1", open(herdr, takesFocus = true).paneId)
        assertEquals(listOf(true), herdr.focusRequests)
    }

    @Test
    fun `a group opens in the background`() = runTest {
        val herdr = workspace(live)
        val other = Worktree(path = "/home/dev/projects/worktrees/other/TASK-8", branch = "feature/TASK-8")
        val group = WorktreeGroup("feature/TASK-8", listOf(GroupWorktree("app", config, task), GroupWorktree("api", config, other)))

        val openings = OpenGroupInHerdrUseCase(herdr, environment(declared = true), launcher(herdr))(group)

        assertEquals(listOf(HerdrOutcome.ALREADY_OPEN, HerdrOutcome.OPENED), openings.map { it.result.getOrThrow().outcome })
        assertFocusUntouched(herdr)
    }

    @Test
    fun `the multirepo's agent opens in the background`() = runTest {
        val pane = HerdrPane("w7:p1", "w7", product)
        val workspaces = listOf(HerdrWorkspace("w7", "product", worktreePath = null))
        val cases = listOf(
            FakeHerdrClient() to HerdrOutcome.OPENED,
            FakeHerdrClient(workspaces = workspaces, panes = listOf(pane)) to HerdrOutcome.STARTED_AGENT,
            FakeHerdrClient(workspaces = workspaces, panes = listOf(pane), busyPanes = setOf("w7:p1")) to HerdrOutcome.STARTED_AGENT,
            FakeHerdrClient(workspaces = workspaces, panes = listOf(pane), shellDirectories = mapOf("w7:p1" to HerdrShellDirectory.Lost)) to HerdrOutcome.STARTED_AGENT,
            FakeHerdrClient(workspaces = workspaces, panes = listOf(pane.copy(agent = "claude", agentStatus = "idle"))) to HerdrOutcome.ALREADY_OPEN,
        )
        cases.forEach { (herdr, outcome) ->
            assertEquals(outcome, openAgent(herdr).outcome)
            assertFocusUntouched(herdr)
        }
    }
}

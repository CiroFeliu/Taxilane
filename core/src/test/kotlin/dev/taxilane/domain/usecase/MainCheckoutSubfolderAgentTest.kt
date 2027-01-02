package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeClaudeSessionRegistry
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.ClaudeSession
import dev.taxilane.domain.model.HerdrAppSpace
import dev.taxilane.domain.model.HerdrAppTerminal
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunnerOutcome
import dev.taxilane.domain.model.Worktree
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class MainCheckoutSubfolderAgentTest {

    private val repository = "/home/dev/projects/main-repo"
    private val main = Worktree(path = repository, branch = "develop", isMain = true)
    private val task = Worktree(path = "/home/dev/projects/worktrees/TASK-8", branch = "feature/TASK-8")
    private val config = ProjectConfig(
        baseRepositoryPath = repository,
        worktreesRoot = "/home/dev/projects/worktrees",
        secretFiles = emptyList(),
        agentLaunchConfig = AgentLaunchConfig(agentCommand = "claude", useHeadroom = false),
    )
    private val git = FakeShellCommandExecutor { command -> success(command, "$repository/.git\n$repository/.git\n") }

    private fun detection(app: FakeHerdrAppClient, checkouts: Set<String> = emptySet()) = DetectRunningAgentsUseCase(
        FakeShellCommandExecutor { success(it, "") },
        hasGitEntry = checkouts::contains,
        herdrApp = HerdrAppAgentReader(app) { 1_000L },
        canonical = { it },
    )

    private fun opening(app: FakeHerdrAppClient, checkouts: Set<String> = emptySet()) = opening(herdrAppLauncherSeeingCheckouts(app, checkouts))

    private fun opening(launcher: HerdrAppAgentLauncher) = OpenWorktreeInHerdrAppUseCase(
        config,
        ResolveWorktreeEnvironmentUseCase(git, FakeRepositoryProvisioningSource(), FakeEnvironmentStateStore(), FakePortProbe(), trust = FakeRepositoryTrust(approvesEverything = true)),
        launcher,
    )

    private fun claudeIn(address: String, folder: String) = HerdrAppTerminal(address, folder, AgentState.IDLE, "main-repo / 1", "claude")

    @Test
    fun `an agent in a subfolder of the main checkout is focused, not started again`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(HerdrAppTerminal("t5", "$repository/app", AgentState.WORKING, "main-repo / 1", "claude")),
            spaces = listOf(HerdrAppSpace("sp5", "main-repo", "$repository/app", listOf("t5"))),
        )
        val detect = detection(app)
        val open = opening(app)

        val shown = detect(listOf(AgentSearch(listOf("claude"), listOf(main, task)))).getOrThrow()[repository].orEmpty().single().herdrAppTerminal
        val opening = open(main, terminal = shown).getOrThrow()

        assertEquals("t5", shown)
        assertEquals(RunnerOutcome.FOCUSED, opening.outcome)
        assertEquals(listOf("t5"), app.focused)
        assertEquals(emptyList(), app.launched)
    }

    @Test
    fun `an agent of a checkout nested in the main one is neither shown in its row nor focused`() = runTest {
        val nested = "$repository/vendor/library"
        val app = FakeHerdrAppClient(
            terminals = listOf(HerdrAppTerminal("t6", "$nested/src", AgentState.WORKING, "library / 1", "claude")),
            spaces = listOf(HerdrAppSpace("sp6", "library", nested, listOf("t6"))),
        )

        val shown = detection(app, setOf(nested))(listOf(AgentSearch(listOf("claude"), listOf(main, task)))).getOrThrow()[repository].orEmpty()
        val opened = opening(app, setOf(nested))(main).getOrThrow()

        assertEquals(emptyList(), shown)
        assertEquals(RunnerOutcome.OPENED, opened.outcome)
        assertEquals(emptyList(), app.focused)
        assertEquals("space", app.launched.single().kind)
    }

    @Test
    fun `a new agent of the main checkout joins the space open in one of its subfolders`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(HerdrAppTerminal("t5", "$repository/app", null, "main-repo / 1")),
            spaces = listOf(HerdrAppSpace("sp5", "main-repo", "$repository/app", listOf("t5"))),
        )

        val opened = opening(app)(main).getOrThrow()

        assertEquals(RunnerOutcome.STARTED_AGENT, opened.outcome)
        assertEquals("sp5", app.launched.single().target)
    }

    @Test
    fun `an agent in a subfolder of a worktree is focused`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(HerdrAppTerminal("t7", "${task.path}/app", AgentState.IDLE, "TASK-8 / 1", "claude")),
            spaces = listOf(HerdrAppSpace("sp7", "TASK-8", task.path, listOf("t7"))),
        )

        val shown = detection(app)(listOf(AgentSearch(listOf("claude"), listOf(main, task)))).getOrThrow()[task.path].orEmpty().single().herdrAppTerminal
        val opened = opening(app)(task, terminal = shown).getOrThrow()

        assertEquals(RunnerOutcome.FOCUSED, opened.outcome)
        assertEquals(listOf("t7"), app.focused)
    }

    @Test
    fun `a focused agent in a subfolder reports the session of its own folder`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(claudeIn("t5", "$repository/app")))
        val registry = FakeClaudeSessionRegistry(listOf(ClaudeSession(41, repository, "main-repo"), ClaudeSession(42, "$repository/app", "main-repo-app")))
        val naming = ClaudeSessionNaming(registry, isClaudeProcessAlive = { true }, timeout = 10.seconds)

        val opened = opening(herdrAppLauncherSeeingCheckouts(app, emptySet(), naming))(main).getOrThrow()

        assertEquals("main-repo-app", opened.sessionName)
    }

    @Test
    fun `the agent in the checkout's own folder is focused before one in a subfolder`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(claudeIn("t5", "$repository/docs"), claudeIn("t6", repository)))

        opening(app)(main).getOrThrow()

        assertEquals(listOf("t6"), app.focused)
    }

    @Test
    fun `a new session goes to the checkout's own space before a subfolder's`() = runTest {
        val app = FakeHerdrAppClient(
            spaces = listOf(HerdrAppSpace("sp5", "docs", "$repository/docs", emptyList()), HerdrAppSpace("sp6", "main-repo", repository, emptyList())),
        )

        opening(app)(main, newSession = true).getOrThrow()

        assertEquals("sp6", app.launched.single().target)
    }

    @Test
    fun `a terminal reached through a link into a nested checkout isn't the main checkout's`() = runTest {
        val nested = "$repository/.claude/worktrees/x"
        val app = FakeHerdrAppClient(terminals = listOf(claudeIn("t9", "$repository/current")))
        val launcher = herdrAppLauncherSeeingCheckouts(app, setOf(nested)) { if (it == "$repository/current") "$nested/src" else it }

        val opened = opening(launcher)(main).getOrThrow()

        assertEquals(RunnerOutcome.OPENED, opened.outcome)
        assertEquals(emptyList(), app.focused)
    }
}

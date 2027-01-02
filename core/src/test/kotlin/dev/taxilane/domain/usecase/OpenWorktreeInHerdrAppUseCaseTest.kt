package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeClaudeSessionRegistry
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.ClaudeSession
import dev.taxilane.domain.model.EnvironmentDeclaration
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.HerdrAppSpace
import dev.taxilane.domain.model.HerdrAppTerminal
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.RunnerOutcome
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.insideFolder
import dev.taxilane.domain.model.parseEnvironmentVariable
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class OpenWorktreeInHerdrAppUseCaseTest {

    private val repository = "/home/dev/projects/main-repo"
    private val common = "$repository/.git"
    private val task = Worktree(path = "/home/dev/projects/worktrees/TASK-8", branch = "feature/TASK-8")
    private val config = ProjectConfig(
        baseRepositoryPath = repository,
        worktreesRoot = "/home/dev/projects/worktrees",
        secretFiles = emptyList(),
        agentLaunchConfig = AgentLaunchConfig(agentCommand = "claude", useHeadroom = false),
    )

    private val gitExecutor = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?) =
            FakeShellCommandExecutor.success(command, "$common/worktrees/TASK-8\n$common\n")
    }

    private fun provisioning(vararg variables: Pair<String, String>) = FakeRepositoryProvisioningSource(
        byRepository = mapOf(
            repository to RepositoryProvisioning(
                environment = EnvironmentDeclaration(variables.map { (name, value) -> parseEnvironmentVariable(name, value) }),
            ),
        ),
    )

    private fun launcher(
        app: FakeHerdrAppClient,
        registry: FakeClaudeSessionRegistry? = null,
        usesPowerShell: Boolean = false,
        inside: (String, String) -> Boolean = { path, root -> path == root || path.startsWith("$root/") },
    ) = herdrAppLauncher(
        app,
        ClaudeSessionNaming(registry, isClaudeProcessAlive = { true }, timeout = 10.seconds),
        usesPowerShell = usesPowerShell,
        inside = inside,
    )

    private fun useCase(
        app: FakeHerdrAppClient,
        source: FakeRepositoryProvisioningSource = provisioning(),
        registry: FakeClaudeSessionRegistry? = null,
        usesPowerShell: Boolean = false,
        inside: (String, String) -> Boolean = { path, root -> path == root || path.startsWith("$root/") },
    ) = OpenWorktreeInHerdrAppUseCase(
        config,
        ResolveWorktreeEnvironmentUseCase(gitExecutor, source, FakeEnvironmentStateStore(), FakePortProbe(), trust = FakeRepositoryTrust(approvesEverything = true)),
        launcher(app, registry, usesPowerShell, inside),
    )

    private fun agentIn(address: String, folder: String = task.path, state: AgentState? = AgentState.IDLE, agent: String = "claude") =
        HerdrAppTerminal(address, folder, state, "TASK-8 / 1", agent)

    @Test
    fun `a worktree without terminals opens as a focused space running the agent with its environment`() = runTest {
        val app = FakeHerdrAppClient()

        val opening = useCase(app, provisioning("API_URL" to "http://localhost"))(task).getOrThrow()

        assertEquals(RunnerOpening(RunnerId.HERDR_APP, RunnerOutcome.OPENED, "t101", "Claude"), opening)
        assertEquals(
            FakeHerdrAppClient.Launched("space", "TASK-8", task.path, listOf("/bin/sh", "-c", "env 'API_URL=http://localhost' claude -n main-repo-task-8")),
            app.launched.single(),
        )
        assertEquals(0, app.windowStarts)
    }

    @Test
    fun `on Windows the agent runs in PowerShell with its environment`() = runTest {
        val app = FakeHerdrAppClient()

        useCase(app, provisioning("API_URL" to "x"), usesPowerShell = true)(task).getOrThrow()

        assertEquals(
            listOf("powershell.exe", "-NoExit", "-Command", "\$env:API_URL = 'x'; claude -n main-repo-task-8"),
            app.launched.single().argv,
        )
    }

    @Test
    fun `a closed window is started and awaited before opening`() = runTest {
        val app = FakeHerdrAppClient(windowRunning = false)

        val opening = useCase(app)(task).getOrThrow()

        assertEquals(1, app.windowStarts)
        assertEquals(RunnerOutcome.OPENED, opening.outcome)
        assertEquals(listOf("windowRunning", "startWindow", "windowRunning", "terminals"), app.events.take(4))
    }

    @Test
    fun `a window that doesn't accept commands in time fails and changes nothing`() = runTest {
        val app = FakeHerdrAppClient(windowRunning = false, startsWindow = false)

        val error = useCase(app)(task).exceptionOrNull()

        assertIs<HerdrAppError.NotStarted>(error)
        assertTrue(error.message.contains("Herdr app"))
        assertTrue(app.launched.isEmpty() && app.focused.isEmpty())
        assertEquals(0, app.terminalReads)
    }

    @Test
    fun `a missing app fails before running anything`() = runTest {
        val app = FakeHerdrAppClient(installed = false)

        assertIs<HerdrAppError.NotInstalled>(useCase(app)(task).exceptionOrNull())
        assertTrue(app.events.isEmpty())
    }

    @Test
    fun `a live agent in the worktree is focused without opening anything`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(agentIn("t7", state = null), agentIn("t8", "${task.path}/app")))

        val opening = useCase(app)(task).getOrThrow()

        assertEquals(RunnerOpening(RunnerId.HERDR_APP, RunnerOutcome.FOCUSED, "t8", "claude"), opening)
        assertEquals(listOf("t8"), app.focused)
        assertTrue(app.launched.isEmpty())
        assertEquals(0, app.spaceReads)
    }

    @Test
    fun `a focused agent reports its Claude session when it's the only one`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(agentIn("t8")))
        val registry = FakeClaudeSessionRegistry(listOf(ClaudeSession(42, task.path, "main-repo-task-8")))

        assertEquals("main-repo-task-8", useCase(app, registry = registry)(task).getOrThrow().sessionName)
        val two = FakeHerdrAppClient(terminals = listOf(agentIn("t8"), agentIn("t9")))
        assertNull(useCase(two, registry = registry)(task).getOrThrow().sessionName)
        val codex = FakeHerdrAppClient(terminals = listOf(agentIn("t8", agent = "codex")))
        assertNull(useCase(codex, registry = registry)(task).getOrThrow().sessionName)
    }

    @Test
    fun `the terminal asked for is focused over the first live one`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(agentIn("t8"), agentIn("t9", agent = "codex")))

        val opening = useCase(app)(task, terminal = "t9").getOrThrow()

        assertEquals(RunnerOpening(RunnerId.HERDR_APP, RunnerOutcome.FOCUSED, "t9", "codex"), opening)
        assertEquals(listOf("t9"), app.focused)
        assertTrue(app.launched.isEmpty())
    }

    @Test
    fun `a terminal asked for that is gone falls back to another live agent`() = runTest {
        val elsewhere = agentIn("t9", "/home/dev/projects/worktrees/TASK-80", agent = "codex")
        val app = FakeHerdrAppClient(terminals = listOf(agentIn("t8"), elsewhere))

        val opening = useCase(app)(task, terminal = "t9").getOrThrow()

        assertEquals(RunnerOpening(RunnerId.HERDR_APP, RunnerOutcome.FOCUSED, "t8", "claude"), opening)
        assertEquals(listOf("t8"), app.focused)
    }

    @Test
    fun `a terminal asked for that is gone, with no live agent, opens the worktree with its agent`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(agentIn("t9", state = null)))

        val opening = useCase(app)(task, terminal = "t9").getOrThrow()

        assertEquals(RunnerOutcome.OPENED, opening.outcome)
        assertTrue(app.focused.isEmpty())
        assertEquals(listOf("/bin/sh", "-c", "claude -n main-repo-task-8"), app.launched.single().argv)
    }

    @Test
    fun `a single Claude asked for by its terminal reports its session`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(agentIn("t8")))
        val registry = FakeClaudeSessionRegistry(listOf(ClaudeSession(42, task.path, "main-repo-task-8")))

        assertEquals("main-repo-task-8", useCase(app, registry = registry)(task, terminal = "t8").getOrThrow().sessionName)
    }

    @Test
    fun `agents elsewhere or not shown in the app aren't focused`() = runTest {
        val hidden = HerdrAppTerminal("t3", task.path, AgentState.WORKING, shownAs = null, agent = "claude")
        val app = FakeHerdrAppClient(terminals = listOf(hidden, agentIn("t4", "/home/dev/projects/worktrees/TASK-80")))

        val opening = useCase(app)(task).getOrThrow()

        assertEquals(RunnerOutcome.OPENED, opening.outcome)
        assertTrue(app.focused.isEmpty())
    }

    @Test
    fun `a space without a live agent gets a focused tab running the agent`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(agentIn("t7", state = null)),
            spaces = listOf(HerdrAppSpace("sp-none", "y", null, emptyList()), HerdrAppSpace("sp-other", "x", "/elsewhere", emptyList()), HerdrAppSpace("sp1", "TASK-8", "/home/dev", listOf("t7"))),
        )

        val opening = useCase(app)(task).getOrThrow()

        assertEquals(RunnerOpening(RunnerId.HERDR_APP, RunnerOutcome.STARTED_AGENT, "t101", "Claude"), opening)
        assertEquals("tab", app.launched.single().kind)
        assertEquals("sp1", app.launched.single().target)
        assertEquals(3, app.currentSpaces.size)
    }

    @Test
    fun `a space whose folder is the worktree is reused even without terminals`() = runTest {
        val app = FakeHerdrAppClient(spaces = listOf(HerdrAppSpace("sp2", "TASK-8", task.path, emptyList())))

        assertEquals(RunnerOutcome.STARTED_AGENT, useCase(app)(task).getOrThrow().outcome)
        assertEquals("sp2", app.launched.single().target)
    }

    @Test
    fun `an agent that reports late is awaited`() = runTest {
        val app = FakeHerdrAppClient(agentReportsAfterReads = 3)

        assertEquals("t101", useCase(app)(task).getOrThrow().handle)
    }

    @Test
    fun `an agent that never reports fails naming the terminal and command, and the terminal stays`() = runTest {
        val app = FakeHerdrAppClient(startsAgents = false)

        val error = useCase(app)(task).exceptionOrNull()

        assertIs<HerdrAppError.AgentNotStarted>(error)
        assertEquals("t101", error.terminal)
        assertEquals("claude -n main-repo-task-8", error.command)
        assertTrue(error.message.contains("t101") && error.message.contains("claude -n main-repo-task-8"))
        assertTrue(app.killed.isEmpty() && app.closedSpaces.isEmpty())
    }

    @Test
    fun `a Claude session appearing in the worktree counts as started`() = runTest {
        val app = FakeHerdrAppClient(startsAgents = false)
        val registry = FakeClaudeSessionRegistry(started = { app.launched.map { ClaudeSession(50, it.folder, "main-repo-task-8") } })

        val opening = useCase(app, registry = registry)(task).getOrThrow()

        assertEquals("main-repo-task-8", opening.sessionName)
    }

    @Test
    fun `a Claude session already running before the launch doesn't count as the unnamed agent starting`() = runTest {
        val app = FakeHerdrAppClient(startsAgents = false)
        val registry = FakeClaudeSessionRegistry(listOf(ClaudeSession(52, task.path, null)))
        val plain = config.copy(agentLaunchConfig = AgentLaunchConfig(agentCommand = "codex", useHeadroom = false))
        val open = OpenWorktreeInHerdrAppUseCase(
            plain,
            ResolveWorktreeEnvironmentUseCase(gitExecutor, provisioning(), FakeEnvironmentStateStore(), FakePortProbe(), trust = FakeRepositoryTrust(approvesEverything = true)),
            launcher(app, registry),
        )

        assertIs<HerdrAppError.AgentNotStarted>(open(task).exceptionOrNull())
    }

    @Test
    fun `an unnamed agent counts as started once any Claude session runs in the worktree`() = runTest {
        val app = FakeHerdrAppClient(startsAgents = false)
        val registry = FakeClaudeSessionRegistry(started = { app.launched.map { ClaudeSession(51, it.folder, null) } })
        val plain = config.copy(agentLaunchConfig = AgentLaunchConfig(agentCommand = "codex", useHeadroom = false))
        val open = OpenWorktreeInHerdrAppUseCase(
            plain,
            ResolveWorktreeEnvironmentUseCase(gitExecutor, provisioning(), FakeEnvironmentStateStore(), FakePortProbe(), trust = FakeRepositoryTrust(approvesEverything = true)),
            launcher(app, registry),
        )

        val opening = open(task).getOrThrow()

        assertEquals(listOf("/bin/sh", "-c", "codex"), app.launched.single().argv)
        assertNull(opening.sessionName)
    }

    @Test
    fun `a new session opens another tab with a distinct name even with a live agent`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(agentIn("t8")), spaces = listOf(HerdrAppSpace("sp1", "TASK-8", task.path, listOf("t8"))))
        val registry = FakeClaudeSessionRegistry(
            listOf(ClaudeSession(42, task.path, "main-repo-task-8")),
            started = { app.launched.map { ClaudeSession(60, it.folder, "main-repo-task-8-2") } },
        )

        val opening = useCase(app, registry = registry)(task, newSession = true).getOrThrow()

        assertEquals(RunnerOpening(RunnerId.HERDR_APP, RunnerOutcome.STARTED_AGENT, "t101", "Claude", "main-repo-task-8-2"), opening)
        assertTrue(app.focused.isEmpty())
        assertEquals(listOf("/bin/sh", "-c", "claude -n main-repo-task-8-2"), app.launched.single().argv)
    }

    @Test
    fun `a new session without a space creates one`() = runTest {
        val app = FakeHerdrAppClient()

        assertEquals(RunnerOutcome.OPENED, useCase(app)(task, newSession = true).getOrThrow().outcome)
    }

    @Test
    fun `terminals under the real folder of a symlinked worktree count as the worktree's`() = runTest {
        val root = Files.createTempDirectory("herdr-app").toRealPath()
        val realFolder = Files.createDirectories(root.resolve("real").resolve("TASK-8")).toString()
        val alias = root.resolve("alias")
        runCatching { Files.createSymbolicLink(alias, root.resolve("real")) }.onFailure { return@runTest }
        val aliasFolder = alias.resolve("TASK-8").toString()
        val app = FakeHerdrAppClient(terminals = listOf(agentIn("t9", realFolder)))
        val open = OpenWorktreeInHerdrAppUseCase(
            config,
            ResolveWorktreeEnvironmentUseCase(gitExecutor, provisioning(), FakeEnvironmentStateStore(), FakePortProbe(), trust = FakeRepositoryTrust(approvesEverything = true)),
            launcher(app, inside = ::insideFolder),
        )

        val opening = open(task.copy(path = aliasFolder)).getOrThrow()

        assertEquals(RunnerOutcome.FOCUSED, opening.outcome)
        assertTrue(insideFolder("$realFolder/app", aliasFolder))
    }

    @Test
    fun `a new session goes to the worktree's own space even when another space listed first holds one of its terminals`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(agentIn("t8"), agentIn("t9")),
            spaces = listOf(HerdrAppSpace("sp0", "TASK-7", "/home/dev/projects/worktrees/TASK-7", listOf("t9")), HerdrAppSpace("sp1", "TASK-8", task.path, listOf("t8"))),
        )

        useCase(app)(task, newSession = true).getOrThrow()

        assertEquals("sp1", app.launched.single().target)
    }

    @Test
    fun `opening the main checkout ignores agents of worktrees nested inside it`() = runTest {
        val nested = "$repository/.claude/worktrees/x"
        val app = FakeHerdrAppClient(terminals = listOf(agentIn("t9", nested)), spaces = listOf(HerdrAppSpace("sp9", "x", nested, listOf("t9"))))

        val open = OpenWorktreeInHerdrAppUseCase(
            config,
            ResolveWorktreeEnvironmentUseCase(gitExecutor, provisioning(), FakeEnvironmentStateStore(), FakePortProbe(), trust = FakeRepositoryTrust(approvesEverything = true)),
            herdrAppLauncherSeeingCheckouts(app, setOf(nested)),
        )

        val opening = open(Worktree(path = repository, branch = "develop")).getOrThrow()

        assertEquals(RunnerOutcome.OPENED, opening.outcome)
        assertTrue(app.focused.isEmpty())
        assertEquals("space", app.launched.single().kind)
    }
}

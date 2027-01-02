package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.HerdrPane
import dev.taxilane.domain.model.HerdrPaneMetadata
import dev.taxilane.domain.model.HerdrPaneProcesses
import dev.taxilane.domain.model.HerdrShellDirectory
import dev.taxilane.domain.model.HerdrPlugin
import dev.taxilane.domain.model.HerdrPluginStep
import dev.taxilane.domain.model.HerdrTab
import dev.taxilane.domain.model.HerdrWorkspace
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.model.HerdrWorktreeOpening
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CliHerdrClientTest {

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/herdr/$name")) { name }.readText().trim()

    private fun client(
        executor: ShellCommandExecutor,
        onPath: Map<String, String> = emptyMap(),
        osName: String = "Mac OS X",
    ) = CliHerdrClient(executor, findExecutable = { onPath[it] }, osName = osName)

    private val worktree = "/home/dev/projects/worktrees/TASK-9"

    @Test
    fun `herdr is installed when it is found`() {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it) }
        assertTrue(client(executor, onPath = mapOf("herdr" to "/home/dev/tools/bin/herdr")).isInstalled())
        assertFalse(client(executor).isInstalled())
    }

    @Test
    fun `location is the herdr binary that would run`() {
        val executor = FakeShellCommandExecutor()

        assertEquals("/home/dev/tools/bin/herdr", client(executor, onPath = mapOf("herdr" to "/home/dev/tools/bin/herdr")).location())
        assertNull(client(executor).location())
    }

    @Test
    fun `a worktree is opened focused under its repository`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("worktree-open.json")) }

        val opening = client(executor).openWorktree("/home/dev/projects/main-repo", worktree, "TASK-9", focus = true)

        assertEquals(HerdrWorktreeOpening(workspaceId = "w5", rootPaneId = "w5:p1", alreadyOpen = false), opening)
        assertEquals(
            listOf(
                "herdr", "worktree", "open", "--cwd", "/home/dev/projects/main-repo", "--path", worktree,
                "--label", "TASK-9", "--focus",
            ),
            executor.executedCommands.single(),
        )
        assertEquals(CommandTimeouts.LOCAL_TOOL, executor.timeouts.values.single())
    }

    @Test
    fun `an already open worktree is reported as such`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("worktree-open-already.json")) }

        val opening = client(executor).openWorktree("/home/dev/projects/main-repo", worktree, "TASK-9", focus = true)

        assertTrue(opening.alreadyOpen)
        assertEquals("w5:p1", opening.rootPaneId)
    }

    @Test
    fun `a pane is split to the right with its directory and environment`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("pane-split.json")) }

        val pane = client(executor).splitPane("w5:p1", worktree, listOf("PORT" to "3100", "APP_SUFFIX" to "-a b=c"), focus = true)

        assertEquals("w5:p2", pane)
        assertEquals(
            listOf(
                "herdr", "pane", "split", "w5:p1", "--direction", "right", "--cwd", worktree,
                "--env", "PORT=3100", "--env", "APP_SUFFIX=-a b=c", "--focus",
            ),
            executor.executedCommands.single(),
        )
    }

    @Test
    fun `a tab is created focused in a workspace with its directory and environment`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("tab-create.json")) }

        val pane = client(executor).createTab("w5", worktree, listOf("PORT" to "3100", "APP_SUFFIX" to "-a b=c"), focus = true)

        assertEquals("w5:p3", pane)
        assertEquals(
            listOf(
                "herdr", "tab", "create", "--workspace", "w5", "--cwd", worktree,
                "--env", "PORT=3100", "--env", "APP_SUFFIX=-a b=c", "--focus",
            ),
            executor.executedCommands.single(),
        )
    }

    @Test
    fun `every command that opens something can leave the focus where it is`() = runTest {
        val executor = FakeShellCommandExecutor {
            FakeShellCommandExecutor.success(it, """{"result":{"workspace":{"workspace_id":"w5"},"root_pane":{"pane_id":"w5:p1"},"pane":{"pane_id":"w5:p2"}}}""")
        }
        val herdr = client(executor)

        herdr.openWorktree("/repo", worktree, "TASK-9", focus = false)
        herdr.splitPane("w5:p1", worktree, listOf("PORT" to "3100"), focus = false)
        herdr.createTab("w5", worktree, listOf("PORT" to "3100"), focus = false)
        herdr.createWorkspace("/repo", "repo", focus = false)

        assertEquals(listOf("worktree", "pane", "tab", "workspace"), executor.executedCommands.map { it[1] })
        executor.executedCommands.forEach { command ->
            assertEquals("--no-focus", command.last())
            assertFalse("--focus" in command, command.toString())
        }
    }

    @Test
    fun `the pane with the focus is told apart from the others`() = runTest {
        val panes = client(
            replying("""{"panes":[{"pane_id":"p1","workspace_id":"w1","focused":true},{"pane_id":"p2","workspace_id":"w1","focused":false},{"pane_id":"p3","workspace_id":"w1"}]}"""),
        ).listPanes()

        assertEquals(listOf("p1"), panes.filter { it.focused }.map { it.paneId })
    }

    @Test
    fun `a tab created without a root pane is an unexpected response`() = runTest {
        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(replying("""{"tab":{"tab_id":"w5:t2"}}""")).createTab("w5", worktree, emptyList(), focus = true) }
        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(replying("""{"root_pane":{}}""")).createTab("w5", worktree, emptyList(), focus = true) }
    }

    @Test
    fun `close and run pass their arguments as they are`() = runTest {
        val executor = FakeShellCommandExecutor { command ->
            FakeShellCommandExecutor.success(command, if ("close" in command) fixture("pane-close.json") else "")
        }
        val herdr = client(executor)

        herdr.closePane("w5:p1")
        herdr.runInPane("w5:p2", "headroom wrap claude")

        assertEquals(
            listOf(listOf("herdr", "pane", "close", "w5:p1"), listOf("herdr", "pane", "run", "w5:p2", "headroom wrap claude")),
            executor.executedCommands,
        )
    }

    @Test
    fun `the workspaces of open worktrees are listed by path`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("worktree-list.json")) }

        val workspaces = client(executor).openWorktreeWorkspaces("/home/dev/projects/main-repo")

        assertEquals(
            mapOf("/home/dev/projects/main-repo" to "w1", worktree to "w2"),
            workspaces,
        )
        assertEquals(
            listOf("herdr", "worktree", "list", "--cwd", "/home/dev/projects/main-repo"),
            executor.executedCommands.single(),
        )
    }

    @Test
    fun `a list without worktrees is an unexpected response`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("pane-close.json")) }

        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor).openWorktreeWorkspaces("/r") }
    }

    @Test
    fun `reloading the config succeeds only when Herdr applies it without diagnostics`() = runTest {
        val applied = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("server-reload-config.json")) }
        val warned = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, """{"result":{"diagnostics":[{"message":"unknown key"}],"status":"applied"}}""") }
        val skipped = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, """{"result":{"status":"unchanged"}}""") }

        assertTrue(client(applied).reloadConfig())
        assertFalse(client(warned).reloadConfig())
        assertFalse(client(skipped).reloadConfig())
        assertEquals(listOf("herdr", "server", "reload-config"), applied.executedCommands.single())
    }

    @Test
    fun `agents are listed with their state, foreground directory, focus, shown name and session`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("agent-list.json")) }

        val agents = client(executor).listAgents()

        assertEquals(
            listOf(
                HerdrAgent("claude", AgentState.WORKING, "/home/dev/projects/TASK-1/app", "w1:p1", sessionId = "0b6f2c1e-1111-4a2b-9c3d-000000000001", tabId = "w1:t9", terminalTitle = "Prepare the release"),
                HerdrAgent("claude", AgentState.BLOCKED, "/home/dev/projects/TASK-2", "w2:p1", focused = true, displayAgent = "claude · needs you", tabId = "w2:tD"),
                HerdrAgent("codex", AgentState.DONE, "/home/dev/projects/TASK-3", "w3:p1"),
                HerdrAgent("gemini", AgentState.IDLE, "/home/dev/projects/TASK-4", "w4:p1"),
                HerdrAgent("aider", null, "/home/dev/projects/TASK-5", "w5:p1"),
                HerdrAgent("opencode", null, "/home/dev/projects/TASK-6", "w6:p1"),
            ),
            agents,
        )
        assertEquals(listOf("herdr", "agent", "list"), executor.executedCommands.single())
    }

    @Test
    fun `tabs are listed with their label`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("tab-list.json")) }

        assertEquals(listOf(HerdrTab("w1:t9", "release notes"), HerdrTab("w2:tD", "2"), HerdrTab("w3:t1", "")), client(executor).listTabs())
        assertEquals(listOf("herdr", "tab", "list"), executor.executedCommands.single())
    }

    @Test
    fun `a response without tabs is unexpected`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("pane-close.json")) }

        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor).listTabs() }
    }

    @Test
    fun `a response without agents is unexpected`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("pane-close.json")) }

        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor).listAgents() }
    }

    @Test
    fun `listing agents with the server stopped fails with Herdr's message`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("server-not-running.json")) }

        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor).listAgents() }
    }

    @Test
    fun `a shell at its prompt owns the pane's foreground process group`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("pane-process-info-prompt.json")) }

        val processes = client(executor).paneProcesses("w2:p1")

        assertEquals(HerdrPaneProcesses(17820, 17820, HerdrShellDirectory.At("/home/dev/projects/worktrees/TASK-9"), setOf(17820)), processes)
        assertTrue(processes!!.atPrompt)
        assertEquals(listOf("herdr", "pane", "process-info", "--pane", "w2:p1"), executor.executedCommands.single())
    }

    @Test
    fun `a pane running a program isn't at its prompt`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("pane-process-info-running.json")) }

        val processes = client(executor).paneProcesses("w2:p1")

        assertEquals(false, processes?.atPrompt)
        assertEquals(setOf(12517L), processes?.foregroundPids)
    }

    @Test
    fun `a shell listed without its directory has lost it`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("pane-process-info-lost-cwd.json")) }

        assertEquals(HerdrPaneProcesses(17820, 17820, HerdrShellDirectory.Lost, setOf(17820)), client(executor).paneProcesses("w2:p1"))
    }

    @Test
    fun `a shell Herdr doesn't list has an unknown directory`() = runTest {
        listOf(
            fixture("pane-process-info-running.json"),
            """{"result":{"process_info":{"shell_pid":17820,"foreground_process_group_id":17820}}}""",
            """{"result":{"process_info":{"shell_pid":17820,"foreground_process_group_id":17820,"foreground_processes":[{"pid":"17820"},"zsh"]}}}""",
        ).forEach { response ->
            val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, response) }

            assertEquals(HerdrShellDirectory.Unknown, client(executor).paneProcesses("w2:p1")?.shellDirectory, response)
        }
        val withoutPids = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, """{"result":{"process_info":{"shell_pid":17820,"foreground_process_group_id":17820,"foreground_processes":[{"pid":"17820"},"zsh"]}}}""") }
        assertEquals(emptySet(), client(withoutPids).paneProcesses("w2:p1")?.foregroundPids)
    }

    @Test
    fun `a pane's recent output is read as plain text`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "dev@host TASK-9 %\n") }

        assertEquals("dev@host TASK-9 %\n", client(executor).readPane("w2:p1"))
        assertEquals(
            listOf("herdr", "pane", "read", "w2:p1", "--source", "recent", "--lines", "50", "--format", "text"),
            executor.executedCommands.single(),
        )
    }

    @Test
    fun `a pane that can't be read has no output`() = runTest {
        listOf(
            FakeShellCommandExecutor { CommandResult(it, 1, """{"error":{"code":"pane_not_found","message":"pane w2:p1 not found"}}""", "") },
            FakeShellCommandExecutor { throw CommandExecutionException(it, IOException("not found")) },
        ).forEach { executor ->
            assertNull(client(executor).readPane("w2:p1"))
        }
    }

    @Test
    fun `unknown pane processes are reported as null instead of failing`() = runTest {
        listOf(
            FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, stderr = "unknown command") },
            FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("pane-close.json")) },
            FakeShellCommandExecutor {
                FakeShellCommandExecutor.success(it, """{"result":{"process_info":{"shell_pid":17820}}}""")
            },
            FakeShellCommandExecutor { throw CommandExecutionException(it, IOException("not found")) },
        ).forEach { executor ->
            assertNull(client(executor).paneProcesses("w2:p1"))
        }
    }

    @Test
    fun `an agent is focused by its pane`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "") }

        client(executor).focusAgent("w2:p1")

        assertEquals(listOf("herdr", "agent", "focus", "w2:p1"), executor.executedCommands.single())
    }

    @Test
    fun `a workspace is closed by its id`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("workspace-close.json")) }

        client(executor).closeWorkspace("w2")

        assertEquals(listOf("herdr", "workspace", "close", "w2"), executor.executedCommands.single())
    }

    @Test
    fun `closing an unknown workspace reports Herdr's message`() = runTest {
        val executor = FakeShellCommandExecutor { CommandResult(it, 1, "", fixture("workspace-close-missing.json")) }

        val error = assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor).closeWorkspace("w99") }

        assertEquals("workspace w99 not found", error.detail)
    }

    @Test
    fun `listing worktrees fails when no server is running`() = runTest {
        val executor = FakeShellCommandExecutor { CommandResult(it, 1, "", fixture("server-not-running.json")) }

        val error = assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor).openWorktreeWorkspaces("/r") }

        assertTrue(error.detail.startsWith("no herdr server is running"), error.detail)
    }

    @Test
    fun `a missing binary means Herdr isn't installed`() = runTest {
        val executor = object : ScriptedShellCommandExecutor() {
            override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult =
                throw CommandExecutionException(command, IOException("No such file"))
        }

        assertFailsWith<WorktreeError.HerdrNotInstalled> { client(executor).closePane("w5:p1") }
    }

    @Test
    fun `a Herdr that is found but can't be started is reported as failed, not as missing`() = runTest {
        val executor = object : ScriptedShellCommandExecutor() {
            override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult =
                throw CommandExecutionException(command, IOException("Bad CPU type in executable"))
        }

        val error = assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor, onPath = mapOf("herdr" to "/usr/local/bin/herdr")).listPlugins() }

        assertEquals("couldn't start it: Bad CPU type in executable", error.detail)
    }

    @Test
    fun `a Herdr command that times out is reported as failed, not as missing`() = runTest {
        val executor = FakeShellCommandExecutor { throw CommandExecutionException.TimedOut(it, CommandTimeouts.LOCAL_TOOL) }

        val error = assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor).closePane("w5:p1") }

        assertTrue(error.detail.startsWith("The command did not finish within"), error.detail)
    }

    @Test
    fun `Herdr's error message is reported from standard error when a command fails`() = runTest {
        val executor = FakeShellCommandExecutor { CommandResult(it, 1, "", fixture("server-not-running.json")) }

        val error = assertFailsWith<WorktreeError.HerdrCommandFailed> {
            client(executor).openWorktree("/home/dev/projects/main-repo", worktree, "TASK-9", focus = true)
        }

        assertEquals("no herdr server is running at /home/dev/.config/herdr/herdr.sock; run `herdr` to start or attach it", error.detail)
    }

    @Test
    fun `an error in the JSON on standard output fails too`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("server-not-running.json")) }

        val error = assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor).closePane("w5:p1") }

        assertTrue(error.detail.startsWith("no herdr server is running"), error.detail)
    }

    @Test
    fun `standard error is reported when there's no JSON`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, stderr = "unknown command") }

        val error = assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor).closePane("w9:p1") }

        assertEquals("unknown command", error.detail)
    }

    @Test
    fun `responses without ids fail`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, """{"id":"x","result":{"type":"ok"}}""") }

        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor).openWorktree("/r", "/w", "w", focus = true) }
        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor).splitPane("w1:p1", "/w", emptyList(), focus = true) }
    }

    @Test
    fun `a failed command that passes an environment keeps the names and hides the values`() = runTest {
        val secret = "postgres://app:made-up-password@db.example.test:5432/app"
        val environment = listOf("DATABASE_URL" to secret, "PORT" to "3100")
        val failures: List<(List<String>) -> CommandResult> = listOf(
            { throw CommandExecutionException(it, IOException("Cannot run ${it.joinToString(" ")}")) },
            { throw CommandExecutionException.TimedOut(it, CommandTimeouts.LOCAL_TOOL) },
            { FakeShellCommandExecutor.failure(it, stderr = "invalid value '$secret' for --env DATABASE_URL=$secret") },
            { FakeShellCommandExecutor.success(it, """{"error":{"message":"can't use $secret on 3100"}}""") },
            { FakeShellCommandExecutor.success(it, """{"result":{}}""") },
        )

        failures.forEach { failure ->
            val herdr = client(FakeShellCommandExecutor(failure), onPath = mapOf("herdr" to "/usr/local/bin/herdr"))
            val errors = listOf(
                assertFailsWith<WorktreeError.HerdrCommandFailed> { herdr.splitPane("w5:p1", worktree, environment, focus = true) },
                assertFailsWith<WorktreeError.HerdrCommandFailed> { herdr.createTab("w5", worktree, environment, focus = true) },
            )

            errors.forEach { error ->
                val shown = listOf(error.command.joinToString(" "), error.detail, error.message).joinToString("\n")
                assertFalse("made-up-password" in shown || "3100" in shown, shown)
                assertEquals(listOf("--cwd", worktree, "--env", "DATABASE_URL=<hidden>", "--env", "PORT=<hidden>", "--focus"), error.command.takeLast(7))
            }
        }
    }

    @Test
    fun `the explanation of a failed command with an environment keeps everything but the values`() = runTest {
        val environment = listOf("API_TOKEN" to "made-up-token-value-1234", "RETRIES" to "2", "DEBUG" to "1", "TASK" to "TASK-9")
        val timedOut = FakeShellCommandExecutor { throw CommandExecutionException.TimedOut(it, CommandTimeouts.LOCAL_TOOL) }
        val refused = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, stderr = "invalid --env API_TOKEN=made-up-token-value-1234") }
        val silent = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, exitCode = 2, stderr = " ") }
        val unstarted = FakeShellCommandExecutor { throw CommandExecutionException(it, IOException("error=2, made-up-token-value-1234")) }
        val unexplained = FakeShellCommandExecutor { throw CommandExecutionException(it, IOException()) }
        val shownCommand = "herdr pane split w5:p1 --direction right --cwd $worktree --env API_TOKEN=<hidden> --env RETRIES=<hidden> --env DEBUG=<hidden> --env TASK=<hidden> --no-focus"

        suspend fun detailWith(executor: ShellCommandExecutor) =
            assertFailsWith<WorktreeError.HerdrCommandFailed> { client(executor, onPath = mapOf("herdr" to "herdr")).splitPane("w5:p1", worktree, environment, focus = false) }.detail

        assertEquals("The command did not finish within ${CommandTimeouts.LOCAL_TOOL}: $shownCommand", detailWith(timedOut))
        assertEquals("invalid --env API_TOKEN=<hidden>", detailWith(refused))
        assertEquals("exit code 2", detailWith(silent))
        assertEquals("couldn't start it: error=<hidden>, <hidden>", detailWith(unstarted))
        assertEquals("couldn't start it", detailWith(unexplained))
    }

    @Test
    fun `the binary is run from where it is found, or by name`() {
        val executor = FakeShellCommandExecutor()

        assertEquals("herdr", client(executor).executable())
        assertEquals("/home/dev/tools/bin/herdr", client(executor, onPath = mapOf("herdr" to "/home/dev/tools/bin/herdr")).executable())
        assertEquals("herdr.exe", client(executor, osName = "Windows 11").executable())
    }

    @Test
    fun `a plain workspace is created focused in a folder with a label`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("workspace-create.json")) }

        val opening = client(executor).createWorkspace("/home/dev/projects/product", "product", focus = true)

        assertEquals(HerdrWorktreeOpening(workspaceId = "w9", rootPaneId = "w9:p1", alreadyOpen = false), opening)
        assertEquals(
            listOf("herdr", "workspace", "create", "--cwd", "/home/dev/projects/product", "--label", "product", "--focus"),
            executor.executedCommands.single(),
        )
    }

    @Test
    fun `workspaces are listed with their worktree when they have one`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("workspace-list.json")) }

        val workspaces = client(executor).listWorkspaces()

        assertEquals(
            listOf(
                HerdrWorkspace("w5", "product", null),
                HerdrWorkspace("wQ", "TASK-1", "/home/dev/projects/product-worktrees/app/TASK-1"),
            ),
            workspaces,
        )
        assertEquals(listOf("herdr", "workspace", "list"), executor.executedCommands.single())
    }

    @Test
    fun `panes are listed with their workspace and directory, and a workspace is focused by id`() = runTest {
        val executor = FakeShellCommandExecutor { command ->
            FakeShellCommandExecutor.success(command, if (command.contains("pane")) fixture("pane-list.json") else """{"id":"x","result":{"type":"ok"}}""")
        }

        val panes = client(executor).listPanes()
        client(executor).focusWorkspace("w5")

        assertEquals(
            listOf(
                HerdrPane("w5:p1", "w5", "/home/dev/projects/product", agent = "claude", agentStatus = "idle"),
                HerdrPane("wQ:p1", "wQ", "/home/dev/projects/product-worktrees/app/TASK-1", agent = null, agentStatus = "unknown"),
            ),
            panes,
        )
        assertTrue(panes[0].hasLiveAgent)
        assertFalse(panes[1].hasLiveAgent)
        assertEquals(listOf("herdr", "pane", "list"), executor.executedCommands.first())
        assertEquals(listOf("herdr", "workspace", "focus", "w5"), executor.executedCommands.last())
    }

    @Test
    fun `panes of one workspace are listed with the workspace filter`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("pane-list.json")) }

        client(executor).listPanes("w5")

        assertEquals(listOf("herdr", "pane", "list", "--workspace", "w5"), executor.executedCommands.single())
    }

    @Test
    fun `a pane without agent status counts as having no agent`() = runTest {
        val executor = FakeShellCommandExecutor {
            FakeShellCommandExecutor.success(it, """{"id":"x","result":{"panes":[{"pane_id":"w1:p1","workspace_id":"w1","cwd":"/home/dev/projects/product"}]}}""")
        }

        val pane = client(executor).listPanes().single()

        assertEquals("unknown", pane.agentStatus)
        assertFalse(pane.hasLiveAgent)
    }

    private fun replying(result: String) = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, """{"result":$result}""") }

    @Test
    fun `openings without a workspace or a root pane are unexpected and already open is read only when boolean`() = runTest {
        listOf("{}", """{"workspace":{"workspace_id":"w1"}}""", """{"root_pane":{"pane_id":"p1"}}""").forEach { result ->
            assertFailsWith<WorktreeError.HerdrCommandFailed>(result) { client(replying(result)).openWorktree("/repo", worktree, "TASK-9", focus = true) }
            assertFailsWith<WorktreeError.HerdrCommandFailed>(result) { client(replying(result)).createWorkspace("/repo", "TASK-9", focus = true) }
        }
        val opened = """{"workspace":{"workspace_id":"w1"},"root_pane":{"pane_id":"p1"},"already_open":"yes"}"""
        assertEquals(false, client(replying(opened)).openWorktree("/repo", worktree, "TASK-9", focus = true).alreadyOpen)
        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(replying("""{"pane":{}}""")).splitPane("p1", worktree, emptyList(), focus = true) }
        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(replying("{}")).listWorkspaces() }
        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(replying("{}")).listPanes(null) }
    }

    @Test
    fun `rows without the fields they need are skipped`() = runTest {
        val worktrees = """{"worktrees":[{"path":"/a"},{"open_workspace_id":"w"},{"path":"/b","open_workspace_id":"w2"}]}"""
        val agents = """{"agents":[{"agent":"claude","pane_id":"p"},{"cwd":"/a","pane_id":"p"},{"agent":"claude","cwd":"/a"},{"agent":"claude","cwd":"/a","pane_id":"p"}]}"""
        val workspaces = """{"workspaces":[{"label":"x"},{"workspace_id":"w1"},{"workspace_id":"w2","worktree":"x"}]}"""
        val panes = """{"panes":[{"workspace_id":"w"},{"pane_id":"p"},{"pane_id":"p2","workspace_id":"w"}]}"""

        assertEquals(mapOf("/b" to "w2"), client(replying(worktrees)).openWorktreeWorkspaces("/repo"))
        assertEquals(listOf("p"), client(replying(agents)).listAgents().map { it.paneId })
        assertEquals(listOf(HerdrWorkspace("w1", "", null), HerdrWorkspace("w2", "", null)), client(replying(workspaces)).listWorkspaces())
        assertEquals(listOf("p2"), client(replying(panes)).listPanes(null).map { it.paneId })
    }

    @Test
    fun `process info without both ids or with text ids has no processes`() = runTest {
        assertNull(client(replying("""{"process_info":{"shell_pid":1}}""")).paneProcesses("p"))
        assertNull(client(replying("""{"process_info":{"shell_pid":"1","foreground_process_group_id":1}}""")).paneProcesses("p"))
        assertNull(client(replying("""{"process_info":{"foreground_process_group_id":1}}""")).paneProcesses("p"))
    }

    @Test
    fun `a failure is described by the error output or the exit code, and an answer that isn't JSON is empty`() = runTest {
        fun failing(stdout: String, stderr: String) = FakeShellCommandExecutor { CommandResult(it, 2, stdout, stderr) }

        assertEquals("from stderr", assertFailsWith<WorktreeError.HerdrCommandFailed> { client(failing("", """{"error":{"message":"from stderr"}}""")).closePane("p") }.detail)
        assertEquals("exit code 2", assertFailsWith<WorktreeError.HerdrCommandFailed> { client(failing("[]", " ")).closePane("p") }.detail)
        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "done") }).listPanes(null) }
    }

    @Test
    fun `a plugin linked to a deleted folder is listed with Herdr's warning`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("plugin-list-broken-link.json")) }

        val plugins = client(executor).listPlugins()

        assertEquals(
            listOf(
                HerdrPlugin(
                    "taxilane.worktrees",
                    enabled = true,
                    sourceKind = "local",
                    root = "/home/dev/projects/worktrees/TASK-7/integrations/herdr",
                    warnings = listOf("manifest unavailable: No such file or directory (os error 2)"),
                ),
            ),
            plugins,
        )
        assertEquals(listOf("herdr", "plugin", "list", "--json"), executor.executedCommands.single())
    }

    @Test
    fun `plugins are listed with their source, and entries without an id or an enabled flag are skipped`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("plugin-list.json")) }

        val plugins = client(executor).listPlugins()

        assertEquals(
            listOf(
                HerdrPlugin(
                    "taxilane.worktrees",
                    enabled = true,
                    sourceKind = "github",
                    root = "/home/dev/.config/herdr/plugins/github-installations/taxilane.worktrees-0/checkout/integrations/herdr",
                ),
                HerdrPlugin("example.other", enabled = false, sourceKind = "local", root = "/home/dev/plugins/other", warnings = listOf("manifest unavailable")),
                HerdrPlugin("example.no-source", enabled = true, sourceKind = null, root = null),
            ),
            plugins,
        )
    }

    @Test
    fun `a plugin list without plugins is unexpected and a stopped server fails with Herdr's message`() = runTest {
        val unexpected = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("pane-close.json")) }
        val stopped = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("server-not-running.json")) }

        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(unexpected).listPlugins() }
        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(stopped).listPlugins() }
    }

    @Test
    fun `plugin changes run each step's arguments`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("plugin-change.json")) }
        val herdr = client(executor)

        herdr.changePlugins(HerdrPluginStep.Unlink("taxilane.worktrees"))
        herdr.changePlugins(HerdrPluginStep.Uninstall("taxilane.worktrees"))
        herdr.changePlugins(HerdrPluginStep.Install("CiroFeliu/Taxilane/integrations/herdr"))

        assertEquals(
            listOf(
                listOf("herdr", "plugin", "unlink", "taxilane.worktrees"),
                listOf("herdr", "plugin", "uninstall", "taxilane.worktrees"),
                listOf("herdr", "plugin", "install", "CiroFeliu/Taxilane/integrations/herdr", "--yes"),
            ),
            executor.executedCommands,
        )
    }

    @Test
    fun `pane metadata is reported as display-only fields guarded by the agent`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "") }

        client(executor).reportPaneMetadata(HerdrPaneMetadata("w1:p2", "claude", "needs you", 42))

        assertEquals(
            listOf(
                listOf(
                    "herdr", "pane", "report-metadata", "w1:p2", "--source", "taxilane", "--seq", "42",
                    "--agent", "claude", "--display-agent", "claude · needs you",
                    "--state-label", "idle=needs you", "--state-label", "working=needs you", "--state-label", "blocked=needs you",
                    "--state-label", "done=needs you", "--state-label", "unknown=needs you",
                ),
            ),
            executor.executedCommands,
        )
    }

    @Test
    fun `translated state labels clear the shown name and leave Herdr's own state visible`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "") }

        client(executor).reportPaneMetadata(HerdrPaneMetadata.translated("w1:p2", "claude", 44, AppLanguage.ENGLISH))

        assertEquals(
            listOf(
                "herdr", "pane", "report-metadata", "w1:p2", "--source", "taxilane", "--seq", "44", "--agent", "claude", "--clear-display-agent",
                "--state-label", "idle=idle", "--state-label", "working=working", "--state-label", "blocked=needs you",
                "--state-label", "done=done", "--state-label", "unknown=unknown",
            ),
            executor.executedCommands.single(),
        )
    }

    @Test
    fun `pane metadata is cleared field by field`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "") }

        client(executor).clearPaneMetadata("w1:p2", 43)

        assertEquals(
            listOf(
                listOf(
                    "herdr", "pane", "report-metadata", "w1:p2", "--source", "taxilane", "--seq", "43",
                    "--clear-display-agent", "--clear-state-labels",
                ),
            ),
            executor.executedCommands,
        )
    }

    @Test
    fun `a metadata report to a stopped server fails with Herdr's message`() = runTest {
        val stopped = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, fixture("server-not-running.json")) }

        assertFailsWith<WorktreeError.HerdrCommandFailed> { client(stopped).clearPaneMetadata("w1:p2", 1) }
    }
}

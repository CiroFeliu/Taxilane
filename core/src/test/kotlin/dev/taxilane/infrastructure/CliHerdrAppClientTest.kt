package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.model.AgentLaunchLine
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.HerdrAppLaunch
import dev.taxilane.domain.model.HerdrAppSpace
import dev.taxilane.domain.model.HerdrAppTerminal
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class CliHerdrAppClientTest {

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/herdr-app/$name")) { name }.readText().trim()

    private val home = "/home/user"
    private val app = "/opt/homebrew/bin/herdr-app"
    private val core = "/opt/homebrew/bin/hc"
    private val worktree = "/home/user/projects/main-repo-worktrees/TASK-123"

    private fun client(
        executor: FakeShellCommandExecutor = FakeShellCommandExecutor(),
        onPath: Map<String, String> = mapOf("herdr-app" to app, "hc" to core),
        files: Set<String> = emptySet(),
        osName: String = "Mac OS X",
        variables: Map<String, String> = emptyMap(),
        sockets: Set<String> = emptySet(),
        launched: MutableList<List<String>> = mutableListOf(),
        launchFailure: Exception? = null,
    ) = CliHerdrAppClient(
        executor,
        findExecutable = { onPath[it] },
        home = home,
        variable = { variables[it] },
        osName = osName,
        isFile = { it in files },
        socketAccepts = { it in sockets },
        launch = { command -> launchFailure?.let { throw it }; launched += command },
    )

    private fun answering(stdout: String) = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, stdout) }

    @Test
    fun `installed only when both the app and the core are found`() {
        assertTrue(client().isInstalled())
        assertEquals(app, client().location())
        assertFalse(client(onPath = mapOf("hc" to core)).isInstalled())
        assertFalse(client(onPath = mapOf("herdr-app" to app)).isInstalled())
        assertNull(client(onPath = mapOf("herdr-app" to app)).location())
        assertNull(client(onPath = mapOf("hc" to core)).location())
    }

    @Test
    fun `finds both commands in the user's local bin folder`() {
        val files = setOf("$home/.local/bin/herdr-app", "$home/.local/bin/hc")

        val found = client(onPath = emptyMap(), files = files)

        assertTrue(found.isInstalled())
        assertEquals("$home/.local/bin/herdr-app", found.location())
    }

    @Test
    fun `looks for the exe files on Windows`() {
        val files = setOf("$home/.local/bin/herdr-app.exe", "$home/.local/bin/hc.exe")

        assertTrue(client(onPath = emptyMap(), files = files, osName = "Windows 11").isInstalled())
        assertFalse(client(onPath = emptyMap(), files = files).isInstalled())
        assertTrue(client(onPath = mapOf("herdr-app.exe" to app, "hc.exe" to core), osName = "Windows 11").isInstalled())
    }

    @Test
    fun `the core runs when its default socket accepts a connection, and nothing is executed`() = runTest {
        val executor = FakeShellCommandExecutor()
        val socket = "$home/.local/state/herdr-core/default/default.sock"

        assertTrue(client(executor, sockets = setOf(socket)).coreRunning())
        assertFalse(client(executor).coreRunning())
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `the core socket follows the session, state folder and explicit socket variables`() {
        assertEquals("/state/herdr-core/work/work.sock", client(variables = mapOf("XDG_STATE_HOME" to "/state", "HC_SESSION" to "work")).coreSocket())
        assertEquals("/run/hc.sock", client(variables = mapOf("HC_SOCKET" to "/run/hc.sock", "HC_SESSION" to "work")).coreSocket())
        assertEquals(
            "$home/.local/state/herdr-core/default/default.sock",
            client(variables = mapOf("HC_SOCKET" to " ", "XDG_STATE_HOME" to "", "HC_SESSION" to "")).coreSocket(),
        )
    }

    @Test
    fun `on Windows the core runs when its server status succeeds`() = runTest {
        val running = answering(fixture("hc-server-status.json"))

        assertTrue(client(running, osName = "Windows 11", onPath = mapOf("herdr-app.exe" to app, "hc.exe" to core)).coreRunning())
        assertEquals(listOf(core, "server", "status", "--json"), running.executedCommands.single())
        val stopped = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it) }
        assertFalse(client(stopped, osName = "Windows 11", onPath = mapOf("herdr-app.exe" to app, "hc.exe" to core)).coreRunning())
        val missing = FakeShellCommandExecutor { throw CommandExecutionException(it, IOException("gone")) }
        assertFalse(client(missing, osName = "Windows 11", onPath = mapOf("herdr-app.exe" to app, "hc.exe" to core)).coreRunning())
    }

    @Test
    fun `without the core installed it isn't running`() = runTest {
        assertFalse(client(onPath = mapOf("herdr-app" to app), sockets = setOf("$home/.local/state/herdr-core/default/default.sock")).coreRunning())
    }

    @Test
    fun `the window runs when its status succeeds`() = runTest {
        val executor = answering(fixture("app-status.json"))

        assertTrue(client(executor).windowRunning())
        assertEquals(listOf(app, "status"), executor.executedCommands.single())
        assertEquals(CommandTimeouts.LOCAL_TOOL, executor.timeouts.values.single())
    }

    @Test
    fun `the window isn't running when its status fails or the app is missing`() = runTest {
        val noWindow = FakeShellCommandExecutor { CommandResult(it, 2, "", fixture("app-status-no-window.txt")) }

        assertFalse(client(noWindow).windowRunning())
        assertFalse(client(onPath = mapOf("hc" to core)).windowRunning())
    }

    @Test
    fun `starting the window launches the app without arguments`() = runTest {
        val launched = mutableListOf<List<String>>()

        client(launched = launched).startWindow()

        assertEquals(listOf(listOf(app)), launched)
    }

    @Test
    fun `a window that can't be launched didn't start, and without the app it isn't installed`() = runTest {
        assertFailsWith<HerdrAppError.NotStarted> { client(launchFailure = IOException("denied")).startWindow() }
        assertFailsWith<HerdrAppError.NotInstalled> { client(onPath = emptyMap()).startWindow() }
    }

    @Test
    fun `terminals are read from the core with folder, status and where the app shows them`() = runTest {
        val executor = answering(fixture("hc-ls-agents.json"))

        val terminals = client(executor).terminals()

        assertEquals(listOf(core, "ls", "--json"), executor.executedCommands.single())
        assertEquals(
            listOf(
                HerdrAppTerminal("t10", worktree, AgentState.BLOCKED, "TASK-123 / 1", "sh"),
                HerdrAppTerminal("t11", worktree, AgentState.IDLE, "TASK-123 / 2", "sh"),
                HerdrAppTerminal("t12", "$worktree/", null, "TASK-123 / 3", "sh"),
                HerdrAppTerminal("t13", "/home/user/projects/main-repo-worktrees/TASK-456/src", AgentState.WORKING, "TASK-456 / 1", "sh"),
                HerdrAppTerminal("t14", "/home/user/projects/main-repo-worktrees/TASK-456", AgentState.DONE, "TASK-123 / 4", "sh"),
                HerdrAppTerminal("t15", worktree, AgentState.BLOCKED, null, "sh"),
            ),
            terminals,
        )
    }

    @Test
    fun `terminals skip finished and incomplete rows and unknown statuses`() = runTest {
        val listing = """{"terminals":[
            {"address":"t1","cwd":"/a","state":"finished","status":"idle"},
            {"address":"t2","state":"live"},
            {"cwd":"/b"},
            {"address":"t3","cwd":"/c","status":"thinking"},
            {"address":"t4","cwd":"/d","status":7},
            {"address":"t5","cwd":"/e","agent":"claude-code"},
            {"address":"t6","cwd":"/f","agent":"codex"},
            "noise"
        ]}"""

        assertEquals(
            listOf(HerdrAppTerminal("t3", "/c"), HerdrAppTerminal("t4", "/d"), HerdrAppTerminal("t5", "/e", agent = "claude"), HerdrAppTerminal("t6", "/f", agent = "codex")),
            client(answering(listing)).terminals(),
        )
        assertEquals(emptyList(), client(answering(fixture("hc-ls-empty.json"))).terminals())
    }

    @Test
    fun `spaces are read from the window with their folder and terminals`() = runTest {
        val executor = answering(fixture("app-ls.json"))

        val spaces = client(executor).spaces()

        assertEquals(listOf(app, "ls"), executor.executedCommands.single())
        assertEquals(HerdrAppSpace("sp6ebdd474fc2cd4bbc1809d60e8ab4242", "TASK-123", worktree, listOf("t10", "t11", "t12", "t14")), spaces.first())
        assertEquals(listOf("t13"), spaces[1].terminals)
    }

    @Test
    fun `spaces skip rows without an id and tolerate missing tabs`() = runTest {
        val listing = """{"spaces":[{"name":"x"},{"id":"sp1"},{"id":"sp2","tabs":[{"id":"tb"},"noise",{"terminals":[{"pane":"p"},{"terminal":"t9"}]}]}]}"""

        assertEquals(
            listOf(HerdrAppSpace("sp1", null, null, emptyList()), HerdrAppSpace("sp2", null, null, listOf("t9"))),
            client(answering(listing)).spaces(),
        )
    }

    @Test
    fun `a new space runs the agent focused in the folder and returns its ids`() = runTest {
        val executor = answering(fixture("do-space-new.json"))

        val launch = client(executor).newSpace("TASK-123", worktree, listOf("/bin/sh", "-c"), AgentLaunchLine.plain("A='1' claude"), focus = true)

        assertEquals(HerdrAppLaunch("sp58714fe87cf321a72dd1cff86dda10b4", "tbe52f7b70fddc160bed4544dfe482a47b", "t1"), launch)
        assertEquals(
            listOf(app, "do", "space.new", "--name", "TASK-123", "--folder", worktree, "--argv", """["/bin/sh","-c","A='1' claude"]""", "--focus", "true"),
            executor.executedCommands.single(),
        )
    }

    @Test
    fun `a new tab runs the agent focused in the space`() = runTest {
        val executor = answering(fixture("do-tab-new.json"))

        val launch = client(executor).newTab("sp58714fe87cf321a72dd1cff86dda10b4", worktree, emptyList(), AgentLaunchLine.plain("claude"), focus = true)

        assertEquals("t2", launch.terminal)
        assertEquals(
            listOf(app, "do", "tab.new", "--space", "sp58714fe87cf321a72dd1cff86dda10b4", "--folder", worktree, "--argv", """["claude"]""", "--focus", "true"),
            executor.executedCommands.single(),
        )
    }

    @Test
    fun `without the focus a new space and a new tab say so`() = runTest {
        val executor = answering(fixture("do-space-new.json"))

        client(executor).newSpace("TASK-123", worktree, emptyList(), AgentLaunchLine.plain("claude"), focus = false)
        client(executor).newTab("sp1", worktree, emptyList(), AgentLaunchLine.plain("claude"), focus = false)

        assertEquals(listOf("space.new", "tab.new"), executor.executedCommands.map { it[2] })
        assertTrue(executor.executedCommands.all { it.takeLast(2) == listOf("--focus", "false") }, executor.executedCommands.toString())
    }

    @Test
    fun `a launch answer without its ids is unexpected`() = runTest {
        listOf("""{"tab":"tb","terminal":"t1"}""", """{"space":"sp","terminal":"t1"}""", """{"space":"sp","tab":"tb"}""", "", "not json").forEach { answer ->
            val error = assertFailsWith<HerdrAppError.CommandFailed> { client(answering(answer)).newSpace("x", worktree, emptyList(), AgentLaunchLine.plain("claude"), focus = true) }
            assertEquals("The Herdr app couldn't open the worktree: unexpected response from the Herdr app", error.message)
        }
    }

    @Test
    fun `focusing, closing and killing run their commands`() = runTest {
        val executor = answering(fixture("do-ok.json"))
        val herdrApp = client(executor)

        herdrApp.focusAgent("t7")
        herdrApp.closeSpace("sp1")
        herdrApp.killTerminal("t8")

        assertEquals(
            listOf(
                listOf(app, "do", "agent.focus", "--terminal", "t7"),
                listOf(app, "do", "space.close", "--id", "sp1", "--confirmed", "true"),
                listOf(core, "kill", "t8", "--json"),
            ),
            executor.executedCommands,
        )
    }

    @Test
    fun `an app error fails with its own text`() = runTest {
        val executor = FakeShellCommandExecutor { CommandResult(it, 1, fixture("do-error.json"), "") }

        val error = assertFailsWith<HerdrAppError.CommandFailed> { client(executor).closeSpace("s-does-not-exist") }

        assertEquals("The Herdr app couldn't open the worktree: no space \"s-does-not-exist\"", error.message)
        assertEquals(listOf(app, "do", "space.close", "--id", "s-does-not-exist", "--confirmed", "true"), error.command)
    }

    @Test
    fun `a core error on standard error fails with its message`() = runTest {
        val stderr = """{"error":{"hint":"see hc ls","kind":"not_found","message":"no terminal t9"}}"""
        val executor = FakeShellCommandExecutor { CommandResult(it, 3, "", stderr) }

        val error = assertFailsWith<HerdrAppError.CommandFailed> { client(executor).killTerminal("t9") }

        assertEquals("The Herdr app couldn't open the worktree: no terminal t9", error.message)
    }

    @Test
    fun `an error in a successful answer still fails`() = runTest {
        assertFailsWith<HerdrAppError.CommandFailed> { client(answering(fixture("do-error.json"))).focusAgent("t1") }
    }

    @Test
    fun `a failure without a message names the standard error or the exit code`() = runTest {
        val plain = FakeShellCommandExecutor { CommandResult(it, 2, "", "herdr-app: no Herdr window\n") }
        val silent = FakeShellCommandExecutor { CommandResult(it, 4, "", "") }
        val odd = FakeShellCommandExecutor { CommandResult(it, 5, """{"error":{"kind":"x"}}""", """{"error":42}""") }

        assertEquals("The Herdr app couldn't open the worktree: herdr-app: no Herdr window", assertFailsWith<HerdrAppError.CommandFailed> { client(plain).spaces() }.message)
        assertEquals("The Herdr app couldn't open the worktree: exit code 4", assertFailsWith<HerdrAppError.CommandFailed> { client(silent).spaces() }.message)
        assertEquals("The Herdr app couldn't open the worktree: {\"error\":42}", assertFailsWith<HerdrAppError.CommandFailed> { client(odd).spaces() }.message)
    }

    @Test
    fun `listings without their array are unexpected`() = runTest {
        assertFailsWith<HerdrAppError.CommandFailed> { client(answering("{}")).terminals() }
        assertFailsWith<HerdrAppError.CommandFailed> { client(answering("{}")).spaces() }
        assertFailsWith<HerdrAppError.CommandFailed> { client(answering("[]")).terminals() }
    }

    @Test
    fun `a command that can't start means the app isn't installed, and one that hangs fails`() = runTest {
        val missing = FakeShellCommandExecutor { throw CommandExecutionException(it, IOException("gone")) }
        val hanging = FakeShellCommandExecutor { throw CommandExecutionException.TimedOut(it, 60.seconds) }

        assertFailsWith<HerdrAppError.NotInstalled> { client(missing).terminals() }
        assertFailsWith<HerdrAppError.CommandFailed> { client(hanging).terminals() }
        assertFalse(client(missing).windowRunning())
    }

    @Test
    fun `commands fail as not installed when their program is missing`() = runTest {
        assertFailsWith<HerdrAppError.NotInstalled> { client(onPath = mapOf("herdr-app" to app)).terminals() }
        assertFailsWith<HerdrAppError.NotInstalled> { client(onPath = mapOf("hc" to core)).spaces() }
    }
}

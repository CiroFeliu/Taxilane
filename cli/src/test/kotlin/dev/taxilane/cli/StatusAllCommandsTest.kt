package dev.taxilane.cli

import dev.taxilane.engine.fakeEngine
import dev.taxilane.domain.FakeAgentSessionStore
import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeHerdrConfigSource
import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.FakeMachineCapacity
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeResourceLimitsRepository
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.io.AgentSessionStore
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.ProjectRepository
import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.OutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class StatusAllCommandsTest {

    private val home = FICTIONAL_HOME
    private val main = "$home/projects/main-repo"
    private val task = "$home/projects/main-repo-worktrees/TASK-1"
    private val other = "$home/projects/other-repo"
    private val mainProject = Project("p1", "main-repo", ProjectConfig(main, "$home/projects/main-repo-worktrees", emptyList()))
    private val otherProject = Project("p2", "other-repo", ProjectConfig(other, "$home/projects/other-repo-worktrees", emptyList()))

    private val out = StringBuilder()
    private val err = StringBuilder()

    private val files = InMemoryFileManager().apply {
        listOf(main, "$main/.git", task, other, "$other/.git").forEach(::createDirectory)
        listOf(main, other).forEach { writeText("$it/.git/HEAD", "ref: refs/heads/main") }
    }

    private inner class Git : ScriptedShellCommandExecutor() {
        val calls = mutableListOf<Pair<List<String>, String?>>()
        val changes = mutableMapOf<String, Int>()
        var claudeIn: String? = null
        var backgroundShell = ""
        val brokenRepositories = mutableSetOf<String>()
        val failingPrograms = mutableSetOf<String>()
        var onGit: suspend () -> Unit = {}
        var timesOut: (List<String>) -> Boolean = { false }
        var killed: (List<String>) -> Boolean = { false }
        var recordsBases = false
        val enclosing = mutableMapOf<String, String>()

        fun count(vararg prefix: String) = calls.count { it.first.take(prefix.size) == prefix.toList() }

        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
            synchronized(calls) { calls += command to workingDirectory }
            if (command.first() == "git") onGit()
            if (timesOut(command)) throw CommandExecutionException.TimedOut(command, 10.seconds)
            return failure(command, workingDirectory) ?: repository(command, workingDirectory) ?: refs(command) ?: ok(command, agentProcesses(command))
        }

        private fun ok(command: List<String>, stdout: String) = CommandResult(command, 0, stdout, "")

        private fun failure(command: List<String>, workingDirectory: String?): CommandResult? = when {
            killed(command) -> CommandResult(command, 137, "", "")
            command.first() in failingPrograms -> CommandResult(command, 128, "", "")
            workingDirectory in brokenRepositories -> CommandResult(command, 128, "", "fatal: not a git repository (or any of the parent directories): .git")
            else -> null
        }

        private fun repository(command: List<String>, workingDirectory: String?): CommandResult? = when {
            command.take(3) == listOf("git", "worktree", "list") -> ok(command, porcelain(enclosing[workingDirectory] ?: workingDirectory))
            "--show-prefix" in command -> ok(command, enclosing[workingDirectory]?.let { "${workingDirectory?.removePrefix("$it/")}/\n" } ?: "\n")
            "--show-toplevel" in command -> ok(command, "$workingDirectory\n")
            "--git-common-dir" in command -> ok(command, "$workingDirectory/.git\n")
            "status" in command -> ok(command, " M a.kt\n".repeat(changes[workingDirectory] ?: 0))
            else -> null
        }

        private fun refs(command: List<String>): CommandResult? = when {
            command.take(3) == listOf("git", "config", "--get-regexp") -> ok(command, "branch.feature/TASK-1.gh-merge-base epic/x\n".takeIf { recordsBases }.orEmpty())
            recordsBases && command.last() in listOf("refs/heads/main", "refs/heads/epic/x") -> ok(command, "abc123\n")
            command.take(2) in listOf(listOf("git", "symbolic-ref"), listOf("git", "rev-parse")) -> CommandResult(command, 1, "", "")
            else -> null
        }

        private fun agentProcesses(command: List<String>, program: String = command.first()): String = when {
            claudeIn == null -> ""
            program == "lsof" -> "p4242\ncclaude\nfcwd\nn$claudeIn\n"
            command.last() == "ppid=,command=" -> backgroundShell
            program == "ps" -> "4242 /home/dev/.local/bin/claude\n"
            else -> ""
        }

        private fun porcelain(repository: String?): String = when (repository) {
            main -> "worktree $main\nHEAD 1111111111111111111111111111111111111111\nbranch refs/heads/main\n\n" +
                "worktree $task\nHEAD 2222222222222222222222222222222222222222\nbranch refs/heads/feature/TASK-1\n"
            else -> "worktree $repository\nHEAD 3333333333333333333333333333333333333333\nbranch refs/heads/main\n"
        }
    }

    private val git = Git()
    private var sessionsUnreadable = false
    private val sessions = FakeAgentSessionStore(emptyMap())
    private val sessionStore = object : AgentSessionStore by sessions {
        override fun list(worktreePath: String): List<AgentSessionRecord> =
            if (sessionsUnreadable) throw java.io.IOException("Permission denied") else sessions.list(worktreePath)
    }
    private var herdr = FakeHerdrClient()

    private fun engine(projects: ProjectRepository) = fakeEngine(
        cliEnginePorts(
            executor = git,
            fileManager = files,
            projectRepository = projects,
            provisioningSource = FakeRepositoryProvisioningSource(),
            gradleDaemons = FakeGradleDaemonSource(),
            gradleUserHome = "$home/.gradle",
            environmentStateStore = FakeEnvironmentStateStore(),
            portProbe = FakePortProbe(),
            androidSdk = FakeAndroidSdk(),
            appleSimulators = FakeAppleSimulators(),
            kmpTestWiring = FakeKmpTestWiring(),
            resourceLimits = FakeResourceLimitsRepository(ResourceSettings()),
            machineCapacity = FakeMachineCapacity(),
            derivedData = FakeDerivedDataSource(),
            herdrConfig = FakeHerdrConfigSource(),
            herdr = herdr,
            orca = FakeOrcaClient(installed = false),
            agentSessions = sessionStore,
            environment = hostEnvironment(home),
        ),
    )

    private fun run(
        vararg args: String,
        workingDirectory: String = home,
        projects: ProjectRepository = FakeProjectRepository(listOf(mainProject, otherProject)),
        output: Appendable = out,
    ): Int =
        TaxilaneCli(
            engine = engine(projects),
            workingDirectory = workingDirectory,
            out = output,
            err = err,
            canonicalPath = { it.trimEnd('/') },
            environment = hostEnvironment(home),
        ).run(args.toList())

    private fun json(text: String = out.toString()): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun elements(): List<JsonObject> = json().getValue("projects").jsonArray.map { it.jsonObject }

    private fun statusInside(repository: String): JsonObject {
        out.clear()
        assertEquals(0, run("status", "--json", workingDirectory = repository), err.toString())
        return json().also { out.clear() }
    }

    @Test
    fun `all prints every project with its worktree lines from outside a repository`() {
        git.changes[task] = 2

        assertEquals(0, run("status", "--all"), err.toString())

        assertEquals(
            "main-repo  $main\n" +
                "$main  main  main  changes=0\n" +
                "$task  feature/TASK-1  origin=taxilane  changes=2\n" +
                "\n" +
                "other-repo  $other\n" +
                "$other  main  main  changes=0\n",
            out.toString(),
        )
    }

    @Test
    fun `what one engine remembers on disk doesn't reach the next test's engine`() {
        val writer = engine(FakeProjectRepository()).ports.orcaWorkspaces
        writer.remember("$home/projects")

        assertEquals("$home/projects", writer.workspacesRoot())
        assertEquals(null, engine(FakeProjectRepository()).ports.orcaWorkspaces.workspacesRoot())
    }

    @Test
    fun `each element of all json is the status document of its repository`() {
        git.changes[task] = 2
        val expected = listOf(statusInside(main), statusInside(other))

        assertEquals(0, run("status", "--all", "--json"), err.toString())

        val elements = elements()
        assertEquals(listOf("main-repo", "other-repo"), elements.map { (it.getValue("name") as JsonPrimitive).content })
        assertEquals(listOf("p1", "p2"), elements.map { (it.getValue("id") as JsonPrimitive).content })
        elements.zip(expected).forEach { (element, status) ->
            assertEquals(JsonNull, element.getValue("error"))
            assertEquals(status, JsonObject(element - setOf("name", "id", "error")))
        }
    }

    @Test
    fun `a deleted repository is reported and the others are still read`() {
        files.deleteRecursively(other)

        assertEquals(0, run("status", "--all", "--json"), err.toString())

        val (read, deleted) = elements()
        assertEquals(JsonNull, read.getValue("error"))
        assertEquals(2, read.getValue("worktrees").jsonArray.size)
        assertEquals(JsonPrimitive("no folder at $other"), deleted.getValue("error"))
        assertEquals(JsonPrimitive(other), deleted.getValue("repository"))
        assertEquals(JsonNull, deleted.getValue("mainBranch"))
        assertEquals(JsonArray(emptyList()), deleted.getValue("worktrees"))
    }

    @Test
    fun `a folder that is no longer a repository shows Git's reason as text`() {
        git.brokenRepositories += other

        assertEquals(0, run("status", "--all"), err.toString())

        assertTrue(out.endsWith("other-repo  $other\nerror: fatal: not a git repository (or any of the parent directories): .git\n"), out.toString())
    }

    @Test
    fun `a folder inside another repository that is no longer one shows an error instead of that repository's worktrees`() {
        val nested = "$main/app"
        files.createDirectory(nested)
        git.enclosing[nested] = main
        val projects = FakeProjectRepository(listOf(mainProject, Project("p3", "app", ProjectConfig(nested, "$home/projects/app-worktrees", emptyList()))))

        assertEquals(0, run("status", "--all", "--json", projects = projects), err.toString())

        val (enclosing, inside) = elements()
        assertEquals(2, enclosing.getValue("worktrees").jsonArray.size)
        assertEquals(JsonPrimitive("No Git repository found at $nested"), inside.getValue("error"))
        assertEquals(JsonPrimitive(nested), inside.getValue("repository"))
        assertEquals(JsonArray(emptyList()), inside.getValue("worktrees"))
    }

    @Test
    fun `agents are detected once for every project`() {
        assertEquals(0, run("status", "--all", "--json"), err.toString())

        assertEquals(1, git.count("ps"))
    }

    @Test
    fun `no registered project`() {
        assertEquals(0, run("status", "--all", projects = FakeProjectRepository()))
        assertEquals("No projects registered.\n", out.toString())

        out.clear()
        assertEquals(0, run("status", "--all", "--json", projects = FakeProjectRepository()))
        assertEquals("{\"projects\":[]}\n", out.toString())
    }

    @Test
    fun `an unreadable catalog fails naming the file`() {
        val corrupted = object : ProjectRepository {
            override fun list(): List<Project> = throw WorktreeError.LocalFileUnreadable("$home/.taxilane/projects.json", "unexpected token")
            override fun save(project: Project) = Unit
            override fun delete(id: String) = Unit
        }

        assertEquals(1, run("status", "--all", projects = corrupted))
        assertEquals("taxilane: Can't read $home/.taxilane/projects.json: unexpected token\n", err.toString())
        assertEquals("", out.toString())
    }

    @Test
    fun `all with a path is a usage error`() {
        assertEquals(2, run("status", "--all", main))
        assertEquals("", out.toString())
    }

    private class Checks(private val limit: Int, private val onPause: (Int) -> Unit = {}) {
        var done = 0
        val clock = TestTimeSource()

        fun pause(millis: Long) {
            clock += millis.milliseconds
            done++
            if (done >= limit) throw CancellationException("enough checks")
            onPause(done)
        }
    }

    private fun watch(
        repositories: List<WatchedRepository>,
        checks: Checks,
        output: Appendable = out,
        interval: Int = 5,
        fileManager: FileManager = files,
    ): Int? = runBlocking {
        val reader = RepositoryStatusReader(engine(FakeProjectRepository(listOf(mainProject, otherProject))), { error("not used") }, { RunnerId.HERDR })
        try {
            StatusWatchCommand(reader, fileManager, WatchOutput(output, checks::pause), checks.clock).run(repositories, interval)
        } catch (_: CancellationException) {
            null
        }
    }

    private fun watchingAll() = listOf(WatchedRepository(mainProject, mainProject.config), WatchedRepository(otherProject, otherProject.config))

    private fun lines(): List<JsonObject> = out.lines().filter { it.isNotBlank() }.map(::json)

    @Test
    fun `the first check prints every project as its all element and nothing more while nothing changes`() {
        assertEquals(0, run("status", "--all", "--json"), err.toString())
        val expected = elements()
        out.clear()

        watch(watchingAll(), Checks(limit = 3))

        assertEquals(expected, lines())
    }

    @Test
    fun `a commit in one repository prints a new line for it only`() {
        val checks = Checks(limit = 2) {
            git.changes[main] = 1
            files.writeText("$main/.git/HEAD", "ref: refs/heads/main")
        }

        watch(watchingAll(), checks)

        val names = lines().map { (it.getValue("name") as JsonPrimitive).content }
        assertEquals(listOf("main-repo", "other-repo", "main-repo"), names)
        assertTrue(out.lines().last { it.isNotBlank() }.contains("\"uncommittedChanges\":1"), out.toString())
    }

    @Test
    fun `statuses are re-read only when Git's metadata changes or a minute passes`() {
        val checks = Checks(limit = 13) { git.changes[main] = 1 }

        watch(watchingAll(), checks)

        assertEquals(listOf("main-repo", "other-repo", "main-repo"), lines().map { (it.getValue("name") as JsonPrimitive).content })
        assertEquals(2 * 2, git.count("git", "worktree", "list"))
    }

    private fun assertRecoversOnTheNextCheck(command: String, killed: Boolean = false, isAffected: (JsonObject) -> Boolean) {
        git.changes[main] = 1
        git.recordsBases = true
        val checks = Checks(limit = 3) { done ->
            if (done == 1) files.writeText("$main/.git/HEAD", "ref: refs/heads/main")
            val fails: (List<String>) -> Boolean = { done == 1 && command in it.joinToString(" ") }
            if (killed) git.killed = fails else git.timesOut = fails
        }

        watch(listOf(WatchedRepository(mainProject, mainProject.config)), checks)

        val (good, failed, recovered) = lines()
        assertTrue(isAffected(failed), failed.toString())
        assertEquals(good, recovered)
    }

    private fun firstWorktree(line: JsonObject): JsonObject = line.getValue("worktrees").jsonArray.first().jsonObject

    @Test
    fun `a worktree listing that failed is read again on the next check`() =
        assertRecoversOnTheNextCheck("worktree list") { it.getValue("error") != JsonNull }

    @Test
    fun `a worktree status that failed is read again on the next check`() =
        assertRecoversOnTheNextCheck("status --porcelain") { "statusProblem" in firstWorktree(it) }

    @Test
    fun `a main branch that failed to be read is read again on the next check`() =
        assertRecoversOnTheNextCheck("symbolic-ref") { it.getValue("mainBranch") == JsonNull }

    @Test
    fun `a main branch whose Git was killed is read again on the next check`() =
        assertRecoversOnTheNextCheck("refs/heads/main", killed = true) { it.getValue("mainBranch") == JsonNull }

    @Test
    fun `a recorded base that can't be resolved keeps the watch going and is read again on the next check`() {
        git.recordsBases = true
        git.timesOut = { it.last() == "refs/heads/epic/x" }

        watch(listOf(WatchedRepository(null, mainProject.config)), Checks(limit = 3))

        assertEquals(1, lines().size)
        assertEquals(3, git.count("git", "worktree", "list"))
    }

    @Test
    fun `recorded bases that failed to be read are read again on the next check`() =
        assertRecoversOnTheNextCheck("config --get-regexp") { line -> line.getValue("worktrees").jsonArray.all { it.jsonObject.getValue("base") == JsonNull } }

    @Test
    fun `agents are re-read on every check without a Git change`() {
        val checks = Checks(limit = 2) {
            git.claudeIn = task
            sessions.write(task, AgentSessionRecord("s1", "claude", AgentState.WORKING, System.currentTimeMillis(), null, 4242L))
        }

        watch(watchingAll(), checks)

        assertEquals(3, lines().size, out.toString())
        assertTrue(out.lines().last { it.isNotBlank() }.contains("\"state\":\"working\""), out.toString())
        assertEquals(2, git.count("ps"))
    }

    private fun claudeRunsIn(worktree: String, state: AgentState = AgentState.WORKING) {
        git.claudeIn = worktree
        sessions.write(worktree, AgentSessionRecord("s1", "claude", state, System.currentTimeMillis(), null, 4242L))
    }

    @Test
    fun `a session waiting for a subagent is in background without commands`() {
        git.claudeIn = task
        sessions.write(task, AgentSessionRecord("s1", "claude", AgentState.BACKGROUND, System.currentTimeMillis(), null, 4242L, backgroundAgents = true))

        assertEquals(0, run("status", "--json", workingDirectory = task))

        assertTrue(""""state":"background","stateSource":"claude-code","herdrState":null,"background":[]""" in out.replace(Regex("\\s"), ""), out.toString())
    }

    private fun failingOnTheSecondCheck(program: String) = Checks(limit = 3) { done ->
        if (done == 1) git.failingPrograms += program else git.failingPrograms -= program
    }

    @Test
    fun `a failed process listing between two that work prints nothing`() {
        claudeRunsIn(task)

        watch(watchingAll(), failingOnTheSecondCheck("ps"))

        assertEquals(2, lines().size, out.toString())
        assertEquals(1, sessions.list(task).size)
    }

    @Test
    fun `a failed read of working directories between two that work prints nothing`() {
        claudeRunsIn(task)

        watch(watchingAll(), failingOnTheSecondCheck("lsof"))

        assertEquals(2, lines().size, out.toString())
        assertEquals(1, sessions.list(task).size)
    }

    @Test
    fun `a failed scan while Herdr reports another agent prints nothing`() {
        claudeRunsIn(task)
        herdr = FakeHerdrClient(agents = listOf(HerdrAgent("codex", AgentState.WORKING, other, "w1:p1")))

        watch(watchingAll(), failingOnTheSecondCheck("ps"))

        assertEquals(2, lines().size, out.toString())
        assertEquals(1, sessions.list(task).size)
    }

    private fun codexIn(worktree: String, state: AgentState) = HerdrAgent("codex", state, worktree, "w1:p1")

    private fun agentsOf(line: JsonObject): List<Pair<String, String>> = line.getValue("worktrees").jsonArray
        .flatMap { it.jsonObject.getValue("agents").jsonArray }
        .map { it.jsonObject }
        .map { (it.getValue("name") as JsonPrimitive).content to (it.getValue("state") as JsonPrimitive).content }

    @Test
    fun `an agent a runner reports still changes while the scan fails`() {
        claudeRunsIn(task)
        herdr = FakeHerdrClient(agents = listOf(codexIn(main, AgentState.WORKING)), laterAgents = listOf(listOf(codexIn(main, AgentState.BLOCKED))))

        watch(watchingAll(), failingOnTheSecondCheck("ps"))

        assertEquals(3, lines().size, out.toString())
        assertEquals(listOf("codex" to "blocked", "claude" to "working"), agentsOf(lines().last()))
    }

    @Test
    fun `Claude in background stays in background while the scan fails`() {
        claudeRunsIn(task, AgentState.DONE)
        git.backgroundShell = "4242 /bin/zsh -c source /home/dev/.claude/shell-snapshots/snapshot-zsh-1-a.sh && eval './gradlew test' < /dev/null\n"

        watch(watchingAll(), failingOnTheSecondCheck("ps"))

        assertEquals(2, lines().size, out.toString())
        assertEquals(listOf("claude" to "background"), agentsOf(lines().first()))
    }

    @Test
    fun `an agent that ends is gone with the next scan that works`() {
        claudeRunsIn(task)

        watch(watchingAll(), Checks(limit = 2) { git.claudeIn = null })

        assertEquals(3, lines().size, out.toString())
        assertEquals(emptyList(), agentsOf(lines().last()))
    }

    @Test
    fun `when the first scan fails only the runner's agents show until one works`() {
        claudeRunsIn(task)
        herdr = FakeHerdrClient(agents = listOf(codexIn(other, AgentState.WORKING)))
        git.failingPrograms += "ps"

        watch(watchingAll(), Checks(limit = 2) { git.failingPrograms.clear() })

        assertEquals(listOf(emptyList(), listOf("codex" to "working"), listOf("claude" to "working")), lines().map(::agentsOf))
    }

    @Test
    fun `unreadable session records leave the agent without a state and keep reading the runner's`() {
        claudeRunsIn(task)

        herdr = FakeHerdrClient(agents = listOf(codexIn(other, AgentState.WORKING)), laterAgents = listOf(listOf(codexIn(other, AgentState.BLOCKED))))

        watch(watchingAll(), Checks(limit = 2) { sessionsUnreadable = true })

        assertEquals(listOf("claude" to "null"), agentsOf(lines()[2]))
        assertEquals(listOf("codex" to "blocked"), agentsOf(lines()[3]))
    }

    @Test
    fun `watching one repository prints its status document`() {
        val expected = statusInside(main)

        watch(listOf(WatchedRepository(null, mainProject.config)), Checks(limit = 1))

        assertEquals(listOf(expected), lines())
    }

    @Test
    fun `a repository deleted while watching all gets an error line`() {
        watch(watchingAll(), Checks(limit = 2) { files.deleteRecursively(other) })

        val last = lines().last()
        assertEquals(JsonPrimitive("no folder at $other"), last.getValue("error"))
        assertEquals(JsonArray(emptyList()), last.getValue("worktrees"))
    }

    @Test
    fun `watching one repository that can't be read fails`() {
        git.brokenRepositories += main

        assertFailsWith<WorktreeError> { watch(listOf(WatchedRepository(null, mainProject.config)), Checks(limit = 1)) }
    }

    @Test
    fun `the watch ends when its reader goes away`() {
        assertEquals(0, watch(watchingAll(), Checks(limit = 5), output = closedOutput()))
    }

    @Test
    fun `the watch pauses the interval between checks`() {
        val checks = Checks(limit = 2)
        val start = checks.clock.markNow()

        watch(watchingAll(), checks, interval = 7)

        assertEquals(14.seconds, start.elapsedNow())
    }

    private fun closedOutput() = PrintStream(object : OutputStream() {
        override fun write(b: Int) = throw java.io.IOException("Broken pipe")
    })

    @Test
    fun `the watch command reads one repository or every project and ends when nobody reads it`() {
        assertEquals(0, run("status", "--watch", "--json", workingDirectory = main, output = closedOutput()), err.toString())
        assertEquals(0, run("status", "--watch", "--json", "--all", output = closedOutput()), err.toString())
        assertTrue(git.calls.any { it.first.take(3) == listOf("git", "worktree", "list") && it.second == other })
    }

    @Test
    fun `the watch keeps going while its reader is there`() {
        val captured = java.io.ByteArrayOutputStream()

        watch(watchingAll(), Checks(limit = 2), output = PrintStream(captured, true))

        assertEquals(2, captured.toString().lines().count { it.isNotBlank() })
    }

    @Test
    fun `without a readable Git metadata fingerprint statuses are read on every check`() {
        val unreadable = object : FileManager by files {
            override fun modificationStamps(path: String): List<Pair<String, Long>> = throw java.io.IOException("Permission denied")
        }
        val checks = Checks(limit = 2) { git.changes[main] = 1 }

        watch(watchingAll(), checks, fileManager = unreadable)

        assertEquals(listOf("main-repo", "other-repo", "main-repo"), lines().map { (it.getValue("name") as JsonPrimitive).content })
        assertEquals(2 * 2, git.count("git", "worktree", "list"))
    }

    @Test
    fun `a repository whose git folder is a file is read on every check`() {
        files.deleteRecursively("$main/.git")
        files.writeText("$main/.git", "gitdir: /elsewhere/main-repo.git")
        val checks = Checks(limit = 2) { git.changes[main] = 1 }

        watch(watchingAll(), checks)

        assertEquals(listOf("main-repo", "other-repo", "main-repo"), lines().map { (it.getValue("name") as JsonPrimitive).content })
    }

    @Test
    fun `per-project Git reads share the cap on Git processes`() {
        val projects = (1..12).map { Project("p$it", "repo-$it", ProjectConfig("$home/projects/repo-$it", "$home/projects/repo-$it-worktrees", emptyList())) }
        projects.forEach { files.createDirectory(it.config.baseRepositoryPath) }
        var busy = 0
        var peak = 0
        git.onGit = {
            busy++
            peak = maxOf(peak, busy)
            delay(5)
            busy--
        }

        assertEquals(0, run("status", "--all", "--json", projects = FakeProjectRepository(projects)), err.toString())

        assertTrue(peak in 2..RepositoryStatusReader.MAX_CONCURRENT_STATUS_READS, "peak $peak")
    }

    @Test
    fun `watch without json is a usage error`() {
        assertEquals(2, run("status", "--watch"))
        assertEquals("", out.toString())
    }
}

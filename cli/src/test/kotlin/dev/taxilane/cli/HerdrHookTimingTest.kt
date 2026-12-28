package dev.taxilane.cli

import dev.taxilane.domain.FakeAgentSessionStore
import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeDesktopTurnStore
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeGitHubClient
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeHerdrConfigSource
import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.FakeMachineCapacity
import dev.taxilane.domain.FakeNotificationPreferenceRepository
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeResourceLimitsRepository
import dev.taxilane.domain.FakeRunnerNotificationSource
import dev.taxilane.domain.FakeComposeProjectSource
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.RecordingSystemNotifier
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.io.LanguagePreferenceRepository
import dev.taxilane.domain.io.NoNotificationImages
import dev.taxilane.domain.io.NotificationSetup
import dev.taxilane.domain.io.PendingNotificationStore
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.model.CapacityProfile
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.PendingSession
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.engine.fakeEngine
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HerdrHookTimingTest {

    private val base = "/home/dev/projects/main-repo"
    private val linked = "/home/dev/projects/worktrees/TASK-7"
    private val project = Project(
        id = "p",
        name = "Main repo",
        config = ProjectConfig(baseRepositoryPath = base, worktreesRoot = "/home/dev/projects/worktrees", secretFiles = emptyList()),
    )
    private val insideHerdr = mapOf("HERDR_ENV" to "1", "HERDR_PANE_ID" to "w1:p2")
    private var clock = 0L
    private var gitTakesMillis = 0L

    private val porcelain = "worktree $base\nHEAD 1111111111111111111111111111111111111111\nbranch refs/heads/main\n" +
        "\nworktree $linked\nHEAD 2222222222222222222222222222222222222222\nbranch refs/heads/feature/TASK-7\n"

    private val executor = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
            if (command.take(3) == listOf("git", "worktree", "list")) clock += gitTakesMillis
            return when {
                "--git-dir" in command -> CommandResult(command, 0, "$base/.git\n$base/.git\n", "")
                "--git-common-dir" in command -> CommandResult(command, 0, "$base/.git\n", "")
                command.take(3) == listOf("git", "worktree", "list") -> CommandResult(command, 0, porcelain, "")
                else -> CommandResult(command, 0, "", "")
            }
        }
    }

    private class Setup : NotificationSetup {
        val started = mutableListOf<List<String>>()
        private val stored = mutableListOf<PendingSession>()
        override val notifier = RecordingSystemNotifier()
        override val diagnostics = object : DiagnosticsLog {
            override fun record(entry: DiagnosticEntry) = Unit
            override fun recent(limit: Int) = emptyList<DiagnosticEntry>()
        }
        override val runners = FakeRunnerNotificationSource()
        override val images = NoNotificationImages
        override val preferences = FakeNotificationPreferenceRepository()
        override val language = object : LanguagePreferenceRepository {
            override fun load() = AppLanguage.ENGLISH
            override fun save(language: AppLanguage) = Unit
        }
        override val pending = object : PendingNotificationStore {
            override fun <T> update(block: (List<PendingSession>) -> Pair<List<PendingSession>, T>): T {
                val (next, result) = block(stored.toList())
                stored.clear()
                stored += next
                return result
            }
        }

        override fun startInBackground(arguments: List<String>) {
            started += arguments
        }

        override fun notificationHelper() = null

        override suspend fun pause(millis: Long) = Unit
    }

    private val setup = Setup()

    private fun cli(input: String): TaxilaneCli {
        val environment = hostEnvironment("/home/dev", insideHerdr)
        val files = InMemoryFileManager().apply {
            createDirectory(base)
            createDirectory(linked)
        }
        return TaxilaneCli(
            engine = fakeEngine(
                cliEnginePorts(
                    executor = executor,
                    fileManager = files,
                    projectRepository = FakeProjectRepository(listOf(project)),
                    provisioningSource = FakeRepositoryProvisioningSource(byRepository = mapOf(base to RepositoryProvisioning())),
                    gradleDaemons = FakeGradleDaemonSource(),
                    gradleUserHome = "/home/dev/.gradle",
                    environmentStateStore = FakeEnvironmentStateStore(),
                    portProbe = FakePortProbe(),
                    androidSdk = FakeAndroidSdk(),
                    appleSimulators = FakeAppleSimulators(),
                    kmpTestWiring = FakeKmpTestWiring(),
                    resourceLimits = FakeResourceLimitsRepository(ResourceSettings(CapacityProfile.PER_WORKTREE)),
                    machineCapacity = FakeMachineCapacity(),
                    derivedData = FakeDerivedDataSource(),
                    herdrConfig = FakeHerdrConfigSource(),
                    orca = FakeOrcaClient(installed = false),
                    gitHub = FakeGitHubClient(),
                    workingDirectory = "/",
                    environment = environment,
                    herdr = FakeHerdrClient(),
                    trust = FakeRepositoryTrust(),
                    agentSessions = FakeAgentSessionStore(),
                    desktopTurns = FakeDesktopTurnStore(),
                    composeProjects = FakeComposeProjectSource(),
                    herdrApp = FakeHerdrAppClient(installed = false),
                ),
            ),
            workingDirectory = "/",
            out = StringBuilder(),
            err = StringBuilder(),
            readInput = { input },
            canonicalPath = { it.trimEnd('/') },
            now = { Instant.ofEpochMilli(clock) },
            environment = environment,
            readAnswer = { "y" },
            agentProcessId = { 4242L },
            notificationSetup = setup,
        )
    }

    private fun stateInput(event: String) =
        """{"session_id":"963d9441","transcript_path":"/home/dev/.claude/projects/main-repo/963d9441.jsonl","cwd":"$linked","hook_event_name":"$event"}"""

    private fun sequenceOfLastReport(): Long = setup.started.last { it.take(2) == listOf("hook", "herdr-state") }.let { it[it.indexOf("--seq") + 1].toLong() }

    private fun clearsStartedBy(source: String?): Int {
        val field = source?.let { ""","source":"$it"""" }.orEmpty()
        val before = setup.started.size
        cli("""{"session_id":"963d9441","cwd":"/elsewhere","hook_event_name":"SessionStart"$field}""").run(listOf("hook", "session-start"))
        return setup.started.drop(before).count { it.take(3) == listOf("hook", "herdr-state", "w1:p2") && it.last() == "--clear" }
    }

    @Test
    fun `session-start after a compaction leaves the live session's Herdr pane alone`() {
        assertEquals(0, clearsStartedBy("compact"))
    }

    @Test
    fun `session-start of any other source, or of none, clears the pane`() {
        assertEquals(listOf(1, 1, 1, 1, 1, 1), listOf("startup", "resume", "clear", "fork", "something-new", null).map(::clearsStartedBy))
    }

    @Test
    fun `the Claude process is found when its executable is claude dot exe`() {
        val current = ProcessHandle.current()

        assertEquals(current.pid(), claudeAncestorPid(current) { "C:\\Users\\dev\\.local\\bin\\claude.exe" })
    }

    @Test
    fun `a slow hook of an older event doesn't outrank the report of a newer one`() {
        val stopArrivedAt = 1_000_000L
        val promptArrivedAt = 1_002_000L

        clock = promptArrivedAt
        assertEquals(0, cli(stateInput("UserPromptSubmit")).run(listOf("hook", "agent-state")))
        val promptSequence = sequenceOfLastReport()

        clock = stopArrivedAt
        gitTakesMillis = 5_000
        assertEquals(0, cli(stateInput("Stop")).run(listOf("hook", "agent-state")))
        val stopSequence = sequenceOfLastReport()

        assertEquals(2, setup.started.count { it.take(2) == listOf("hook", "herdr-state") })
        assertTrue(stopSequence < promptSequence, "Stop arrived at $stopArrivedAt and reports $stopSequence; UserPromptSubmit arrived at $promptArrivedAt and reports $promptSequence")
    }

    @Test
    fun `the Claude process is found when its executable is the versioned file of the native installation`() {
        val current = ProcessHandle.current()

        assertEquals(current.pid(), claudeAncestorPid(current) { "/home/dev/.local/share/claude/versions/2.1.50" })
    }
}

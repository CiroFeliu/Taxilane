package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeAgentSessionStore
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.failure
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.io.AgentSessionStore
import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.BackgroundShell
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class DetectAgentsAfterFailedScanTest {

    private val task = Worktree(path = "/home/dev/projects/TASK-1", branch = "feature/TASK-1")
    private val other = Worktree(path = "/home/dev/projects/TASK-2", branch = "feature/TASK-2")
    private val searches = listOf(AgentSearch(listOf("claude"), listOf(task, other)))
    private val gradleShell = "500 /bin/zsh -c source /home/dev/.claude/shell-snapshots/snapshot-zsh-1-a.sh && eval './gradlew test' < /dev/null"

    private val failing = mutableSetOf<String>()
    private var processes = "500 claude"
    private var lsofExitCode = 0
    private var workingDirectories = "p500\ncclaude\nfcwd\nn${task.path}"

    private val executor = FakeShellCommandExecutor { command ->
        when {
            command.first() in failing -> failure(command, exitCode = 127)
            command.first() == "lsof" -> success(command, stdout = workingDirectories).copy(exitCode = lsofExitCode)
            command.last() == "pid=,comm=" -> success(command, stdout = processes)
            else -> success(command, stdout = gradleShell)
        }
    }

    private fun store(state: AgentState) =
        FakeAgentSessionStore(mapOf(task.path to listOf(AgentSessionRecord("s1", "claude", state, updatedAt = 10_000L, pid = 500L))))

    private fun useCase(store: AgentSessionStore, herdr: FakeHerdrClient? = null) =
        DetectRunningAgentsUseCase(executor, herdr, store, now = { 20_000L }, hasGitEntry = { false }, canonical = { it })

    private fun codex(state: AgentState) = HerdrAgent("codex", state, other.path, "w1:p1")

    @Test
    fun `a failed scan keeps the last known agents and says it failed`() = runTest {
        listOf("ps", "lsof").forEach { program ->
            val store = store(AgentState.BLOCKED)
            val detect = useCase(store)
            val first = detect.detect(searches, AgentDetection.NONE).getOrThrow()

            failing += program
            val failed = detect.detect(searches, first).getOrThrow()
            failing.clear()
            val last = detect.detect(searches, failed).getOrThrow()

            assertEquals(AgentState.BLOCKED, first.agents.getValue(task.path).single().state)
            assertEquals(first.agents, failed.agents)
            assertEquals(first.agents, last.agents)
            assertNull(first.scanFailure)
            assertIs<WorktreeError.ProcessListingFailed>(failed.scanFailure)
            assertNull(last.scanFailure)
            assertEquals(1, store.list(task.path).size)
        }
    }

    @Test
    fun `lsof finding no process keeps the last known agents and the session records`() = runTest {
        val store = store(AgentState.BLOCKED)
        val detect = useCase(store)
        val first = detect.detect(searches, AgentDetection.NONE).getOrThrow()

        lsofExitCode = 1
        workingDirectories = ""
        val failed = detect.detect(searches, first).getOrThrow()

        assertEquals(setOf(task.path), first.agents.keys)
        assertEquals(first.agents, failed.agents)
        assertIs<WorktreeError.ProcessListingFailed>(failed.scanFailure)
        assertEquals(1, store.list(task.path).size)
    }

    @Test
    fun `a failed scan keeps the agents outside the runner and reads the runner's again`() = runTest {
        val herdr = FakeHerdrClient(agents = listOf(codex(AgentState.WORKING)), laterAgents = listOf(listOf(codex(AgentState.BLOCKED))))
        val detect = useCase(store(AgentState.WORKING), herdr)
        val first = detect.detect(searches, AgentDetection.NONE).getOrThrow()

        failing += "ps"
        val failed = detect.detect(searches, first).getOrThrow()

        assertEquals(first.agents.getValue(task.path), failed.agents.getValue(task.path))
        assertEquals(AgentState.BLOCKED, failed.agents.getValue(other.path).single().state)
        assertIs<WorktreeError.ProcessListingFailed>(failed.scanFailure)
    }

    @Test
    fun `an agent in background stays in background while processes can't be listed`() = runTest {
        val detect = useCase(store(AgentState.DONE))
        val first = detect.detect(searches, AgentDetection.NONE).getOrThrow()

        failing += "ps"
        val failed = detect.detect(searches, first).getOrThrow()
        val again = detect.detect(searches, failed).getOrThrow()

        val agent = again.agents.getValue(task.path).single()
        assertEquals(AgentState.BACKGROUND, agent.state)
        assertEquals(listOf(BackgroundShell("./gradlew test")), agent.backgroundShells)
    }

    @Test
    fun `an agent that ended is dropped when only its folder can't be read`() = runTest {
        val detect = useCase(store(AgentState.WORKING))
        processes = "500 claude\n501 codex\n502 gemini"
        workingDirectories = "p500\nn${task.path}\np501\nn${task.path}\np502\nn${other.path}"
        val first = detect.detect(searches, AgentDetection.NONE).getOrThrow()
        assertEquals(setOf(task.path, other.path), first.agents.keys)

        failing += "lsof"
        processes = "501 codex\n600 claude"
        val failed = detect.detect(searches, first).getOrThrow()

        assertEquals(mapOf(task.path to listOf("codex")), failed.agents.mapValues { (_, agents) -> agents.map { it.name } })
    }

    @Test
    fun `the last known agents of a worktree that is gone are left out`() = runTest {
        val detect = useCase(store(AgentState.WORKING))
        val first = detect.detect(searches, AgentDetection.NONE).getOrThrow()

        failing += "ps"
        val failed = detect.detect(listOf(AgentSearch(listOf("claude"), listOf(other))), first).getOrThrow()

        assertTrue(failed.agents.isEmpty())
    }

    @Test
    fun `a failed scan keeps the session records and one that works discards the stale ones`() = runTest {
        val store = store(AgentState.WORKING)
        processes = ""

        failing += "ps"
        useCase(store).detect(searches, AgentDetection.NONE).getOrThrow()
        assertEquals(1, store.list(task.path).size)

        failing.clear()
        useCase(store).detect(searches, AgentDetection.NONE).getOrThrow()
        assertTrue(store.list(task.path).isEmpty())
    }

    @Test
    fun `unreadable session records leave the agents without a state`() = runTest {
        val unreadable = object : AgentSessionStore by store(AgentState.WORKING) {
            override fun list(worktreePath: String): List<AgentSessionRecord> = throw IOException("Permission denied")
        }

        val detection = useCase(unreadable).detect(searches, AgentDetection.NONE).getOrThrow()

        assertNull(detection.agents.getValue(task.path).single().state)
        assertNull(detection.scanFailure)
    }

    @Test
    fun `a detection that fails outside the scan fails as a whole`() = runTest {
        val herdr = FakeHerdrClient(agents = listOf(HerdrAgent("codex", AgentState.WORKING, "${other.path}/app", "w1:p1")))
        val detect = DetectRunningAgentsUseCase(executor, herdr, hasGitEntry = { throw IOException("Permission denied") })

        assertIs<IOException>(detect(searches).exceptionOrNull())
    }

    @Test
    fun `only a scan that ran out of time counts as timed out`() {
        val detection = AgentDetection.NONE

        assertFalse(detection.scanTimedOut)
        assertFalse(detection.copyFailing(CommandExecutionException(listOf("ps"), IllegalStateException())).scanTimedOut)
        assertTrue(detection.copyFailing(CommandExecutionException.TimedOut(listOf("ps"), 10.seconds)).scanTimedOut)
    }

    @Test
    fun `a single detection of a project keeps the scan's failure`() = runTest {
        val detect = useCase(store(AgentState.WORKING))
        val config = ProjectConfig(baseRepositoryPath = "/projects/main-repo", worktreesRoot = "/projects", secretFiles = emptyList())
        assertEquals(setOf(task.path), detect.detectOnce(config, listOf(task)).agents.keys)

        failing += "ps"

        assertIs<WorktreeError.ProcessListingFailed>(detect.detectOnce(config, listOf(task)).scanFailure)
    }

    private fun AgentDetection.copyFailing(failure: Throwable) = Result.failure<AgentDetection>(failure).orLast(this)
}

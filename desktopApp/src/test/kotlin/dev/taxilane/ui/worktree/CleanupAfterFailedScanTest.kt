package dev.taxilane.ui.worktree

import dev.taxilane.WorktreeUseCases
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.failure
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.RunningAgentsUnchecked
import dev.taxilane.domain.usecase.AgentDetection
import dev.taxilane.domain.usecase.DetectRunningAgentsUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class CleanupAfterFailedScanTest {

    private val withClaude = "/home/dev/projects/TASK-1"
    private val withCodex = "/home/dev/projects/TASK-2"
    private val free = "/home/dev/projects/TASK-3"
    private val removed = mutableListOf<String>()
    private var scanFailure: ((List<String>) -> Exception)? = null
    private var claudeRuns = true
    private var onRemove: () -> Unit = {}

    private val repository = FakeWorktreeRepository(
        worktrees = listOf(withClaude to "feature/TASK-1", withCodex to "feature/TASK-2", free to "feature/TASK-3"),
        respond = ::respondTo,
    )
    private val codexInHerdr = FakeHerdrClient(agents = listOf(HerdrAgent("codex", AgentState.WORKING, withCodex, "w1:p1")))

    private fun respondTo(command: List<String>): CommandResult? = when {
        command.first() == "ps" -> scanFailure?.let { throw it(command) } ?: success(command, if (claudeRuns) "42 /usr/local/bin/claude\n" else "")
        command.first() == "lsof" -> success(command, "p42\ncclaude\nfcwd\nn$withClaude\n")
        command.take(3) == listOf("git", "worktree", "remove") -> {
            removed += command.last()
            onRemove()
            success(command)
        }
        command.getOrNull(1) == "rev-list" && command.last() != "origin/main...HEAD" -> failure(command, stderr = "no upstream")
        else -> null
    }

    private fun holder(herdr: FakeHerdrClient): ProjectWorktrees {
        val detector = DetectRunningAgentsUseCase(repository.executor, herdr)
        val useCases = repository.useCases().copy(detectAgents = { worktrees -> detector.detectOnce(repository.config, worktrees) })
        return holder(useCases)
    }

    private fun holder(useCases: WorktreeUseCases, dispatcher: CoroutineDispatcher = Dispatchers.Unconfined): ProjectWorktrees =
        ProjectWorktrees(useCases, CoroutineScope(SupervisorJob() + dispatcher), ioDispatcher = dispatcher).also { it.refresh() }

    private fun scanRunsOutOfTime() {
        scanFailure = { CommandExecutionException.TimedOut(it, 10.seconds) }
    }

    private fun scanCannotRun() {
        scanFailure = { CommandExecutionException(it, IOException("No such file")) }
    }

    private fun keptBy(holder: ProjectWorktrees): Set<String> = holder.cleanupKeptForRunningAgent.keys.map { it.path }.toSet()

    @Test
    fun `a cleanup removes nothing when the scan runs out of time, with and without a runner reporting agents`() = runTest {
        listOf(FakeHerdrClient(), codexInHerdr).forEach { herdr ->
            scanFailure = null
            val holder = holder(herdr)
            scanRunsOutOfTime()

            assertNull(holder.cleanUp(CleanupOptions()))

            assertEquals(emptyList(), removed)
            assertIs<RunningAgentsUnchecked>(holder.error)
            assertFalse(holder.cleanupAgents.isUncheckedNoticeShown)
        }
    }

    @Test
    fun `a cleanup keeps the last known agents when the scan fails while a runner reports another`() = runTest {
        val holder = holder(codexInHerdr)
        scanCannotRun()

        assertEquals(1, holder.cleanUp(CleanupOptions())?.removedCount)

        assertEquals(listOf(free), removed)
        assertTrue(holder.cleanupAgents.isUncheckedNoticeShown)
        holder.cleanupAgents.dismissUncheckedNotice()
        assertFalse(holder.cleanupAgents.isUncheckedNoticeShown)
    }

    @Test
    fun `a cleanup after a scan that works shows no notice about the agents`() = runTest {
        val holder = holder(codexInHerdr)

        holder.cleanUp(CleanupOptions())

        assertEquals(listOf(free), removed)
        assertFalse(holder.cleanupAgents.isUncheckedNoticeShown)
    }

    @Test
    fun `a cleanup keeps the last known agents when earlier checks failed too`() = runTest {
        listOf(FakeHerdrClient() to setOf(withClaude), codexInHerdr to setOf(withClaude, withCodex)).forEach { (herdr, kept) ->
            scanFailure = null
            removed.clear()
            val holder = holder(herdr)
            scanCannotRun()
            holder.refresh()

            assertEquals(kept, keptBy(holder))
            holder.cleanUp(CleanupOptions())

            assertEquals(setOf(withClaude, withCodex, free) - kept, removed.toSet())
        }
    }

    @Test
    fun `a cleanup keeps the agents a runner reported when neither the scan nor the runner answers`() = runTest {
        var reported = AgentDetection.of(mapOf(withCodex to listOf(RunningAgent("codex"))), IOException("No such file"))
        val useCases = repository.useCases().copy(detectAgents = { reported })
        val holder = holder(useCases)
        reported = AgentDetection.of(emptyMap(), IOException("No such file"))

        holder.cleanUp(CleanupOptions())

        assertEquals(setOf(withClaude, free), removed.toSet())
    }

    @Test
    fun `no project is cleaned up when the scan of one of them runs out of time`() = runTest {
        val first = holder(FakeHerdrClient())
        val useCases = repository.useCases().copy(detectAgents = { AgentDetection.of(emptyMap(), CommandExecutionException.TimedOut(listOf("ps"), 10.seconds)) })
        val second = holder(useCases)

        assertNull(listOf(first, second).cleanUp(CleanupOptions(), only = null))

        assertEquals(emptyList(), removed)
        assertNull(first.error)
        assertIs<RunningAgentsUnchecked>(second.error)
    }

    @Test
    fun `a check that ends while the cleanup removes doesn't hide that its own scan failed`() = runTest {
        val holder = holder(FakeHerdrClient())
        scanCannotRun()
        onRemove = { holder.applyDetection(AgentDetection.NONE) }

        holder.cleanUp(CleanupOptions())

        assertTrue(holder.cleanupAgents.isUncheckedNoticeShown)
    }

    @Test
    fun `an agent that ended stops keeping its worktree once a scan works`() = runTest {
        val holder = holder(FakeHerdrClient())
        scanCannotRun()
        holder.refresh()
        assertEquals(setOf(withClaude), keptBy(holder))

        scanFailure = null
        claudeRuns = false
        holder.refresh()

        assertEquals(emptySet(), keptBy(holder))
    }
}

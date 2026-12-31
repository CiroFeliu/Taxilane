package dev.taxilane.ui.worktree

import dev.taxilane.WorktreeUseCases
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.failure
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.model.RunningAgent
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
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

class CancelledCleanupAgentsTest {

    private val withClaude = "/home/dev/projects/TASK-1"
    private val free = "/home/dev/projects/TASK-3"
    private val elsewhere = "/home/dev/projects/TASK-4"
    private val removed = mutableListOf<String>()
    private var scanFailure: ((List<String>) -> Exception)? = null
    private var claudeRuns = false

    private val repository = FakeWorktreeRepository(
        worktrees = listOf(withClaude to "feature/TASK-1", free to "feature/TASK-3"),
        respond = ::respondTo,
    )
    private val otherRepository = FakeWorktreeRepository(id = "other-repo", worktrees = listOf(elsewhere to "feature/TASK-4"), respond = ::respondTo)

    private fun respondTo(command: List<String>): CommandResult? = when {
        command.first() == "ps" -> scanFailure?.let { throw it(command) } ?: success(command, if (claudeRuns) "42 /usr/local/bin/claude\n" else "")
        command.first() == "lsof" -> success(command, "p42\ncclaude\nfcwd\nn$withClaude\n")
        command.take(3) == listOf("git", "worktree", "remove") -> {
            removed += command.last()
            success(command)
        }
        command.getOrNull(1) == "rev-list" && command.last() != "origin/main...HEAD" -> failure(command, stderr = "no upstream")
        else -> null
    }

    private fun holder(useCases: WorktreeUseCases, dispatcher: CoroutineDispatcher = Dispatchers.Unconfined): ProjectWorktrees =
        ProjectWorktrees(useCases, CoroutineScope(SupervisorJob() + dispatcher), ioDispatcher = dispatcher).also { it.refresh() }

    @Test
    fun `an agent found by a cancelled cleanup keeps its worktree in the next one`() = runTest {
        val detector = DetectRunningAgentsUseCase(repository.executor, FakeHerdrClient())
        val first = holder(repository.useCases().copy(detectAgents = { worktrees -> detector.detectOnce(repository.config, worktrees) }))
        var secondScan = AgentDetection.of(emptyMap(), CommandExecutionException.TimedOut(listOf("ps"), 10.seconds))
        val second = holder(otherRepository.useCases().copy(detectAgents = { secondScan }))
        claudeRuns = true

        assertNull(listOf(first, second).cleanUp(CleanupOptions(), only = null))
        assertEquals(emptyList(), removed)
        assertEquals(listOf(withClaude), first.cleanupKeptForRunningAgent.keys.map { it.path })

        secondScan = AgentDetection.NONE
        scanFailure = { CommandExecutionException(it, IOException("No such file")) }
        listOf(first, second).cleanUp(CleanupOptions(), only = null)

        assertEquals(setOf(free, elsewhere), removed.toSet())
    }

    @Test
    fun `a cancelled cleanup keeps what a check found while another project was scanned`() = runTest {
        val first = holder(repository.useCases())
        val found = AgentDetection.of(mapOf(withClaude to listOf(RunningAgent("claude"))))
        val second = holder(
            otherRepository.useCases().copy(
                detectAgents = {
                    first.applyDetection(found)
                    AgentDetection.of(emptyMap(), CommandExecutionException.TimedOut(listOf("ps"), 10.seconds))
                },
            ),
        )

        assertNull(listOf(first, second).cleanUp(CleanupOptions(), only = null))

        assertEquals(listOf(withClaude), first.cleanupKeptForRunningAgent.keys.map { it.path })
    }

    @Test
    fun `an older check that ends while another project is scanned does not free the worktree the cleanup found in use`() = runTest {
        val found = AgentDetection.of(mapOf(withClaude to listOf(RunningAgent("claude"))))
        val first = holder(repository.useCases().copy(detectAgents = { found }))
        val second = holder(
            otherRepository.useCases().copy(
                detectAgents = {
                    first.applyDetection(AgentDetection.NONE)
                    AgentDetection.NONE
                },
            ),
        )

        listOf(first, second).cleanUp(CleanupOptions(), only = null)

        assertEquals(setOf(free, elsewhere), removed.toSet())
        first.applyDetection(AgentDetection.NONE)
        assertEquals(emptyList(), first.cleanupKeptForRunningAgent.keys.map { it.path })
    }

    @Test
    fun `a failed check that ends while another project is scanned does not free the worktree Herdr reported in use`() = runTest {
        val failure = CommandExecutionException(listOf("ps"), IOException("No such file"))
        val reportedByHerdr = AgentDetection.of(mapOf(withClaude to listOf(RunningAgent("claude"))), failure)
        val first = holder(repository.useCases().copy(detectAgents = { reportedByHerdr }))
        val second = holder(
            otherRepository.useCases().copy(
                detectAgents = {
                    first.applyDetection(AgentDetection.of(emptyMap(), failure))
                    AgentDetection.NONE
                },
            ),
        )

        listOf(first, second).cleanUp(CleanupOptions(), only = null)

        assertEquals(setOf(free, elsewhere), removed.toSet())
    }

    @Test
    fun `an older check that ends during a cancelled cleanup does not free the worktree in the next one`() = runTest {
        val failure = CommandExecutionException(listOf("ps"), IOException("No such file"))
        var firstScan = AgentDetection.of(mapOf(withClaude to listOf(RunningAgent("claude"))))
        val first = holder(repository.useCases().copy(detectAgents = { firstScan }))
        var secondScan = AgentDetection.of(emptyMap(), CommandExecutionException.TimedOut(listOf("ps"), 10.seconds))
        val second = holder(
            otherRepository.useCases().copy(
                detectAgents = {
                    if (secondScan.scanTimedOut) first.applyDetection(AgentDetection.NONE)
                    secondScan
                },
            ),
        )

        assertNull(listOf(first, second).cleanUp(CleanupOptions(), only = null))
        assertEquals(listOf(withClaude), first.cleanupKeptForRunningAgent.keys.map { it.path })

        firstScan = AgentDetection.of(emptyMap(), failure)
        secondScan = AgentDetection.NONE
        listOf(first, second).cleanUp(CleanupOptions(), only = null)

        assertEquals(setOf(free, elsewhere), removed.toSet())
    }

    @Test
    fun `an agent only Herdr reported during a cleanup is forgotten when Herdr stops reporting it`() = runTest {
        val failure = CommandExecutionException(listOf("ps"), IOException("No such file"))
        val claude = listOf(RunningAgent("claude"))
        val first = holder(repository.useCases().copy(detectAgents = { AgentDetection.of(mapOf(withClaude to claude), failure) }))
        val second = holder(otherRepository.useCases().copy(detectAgents = { AgentDetection.NONE }))

        listOf(first, second).cleanUp(CleanupOptions(), only = null)
        first.applyDetection(AgentDetection.of(mapOf(free to claude), failure))

        assertEquals(listOf(free), first.cleanupKeptForRunningAgent.keys.map { it.path })
    }
}

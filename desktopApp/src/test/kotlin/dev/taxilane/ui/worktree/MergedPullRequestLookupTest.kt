package dev.taxilane.ui.worktree

import dev.taxilane.domain.FakeShellCommandExecutor.Companion.failure
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.usecase.MergeLookup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MergedPullRequestLookupTest {

    private val path = "/home/dev/projects/TASK-123"
    private val tip = "a".repeat(40)
    private val merge = "b".repeat(40)
    private var isRecorded = false
    private val lookups = mutableListOf<MergeLookup>()
    private var answer: suspend () -> Result<Boolean> = { Result.success(false) }
    private val repository = FakeWorktreeRepository(respond = ::respondTo)

    private fun respondTo(command: List<String>): CommandResult? = when {
        command.take(2) == listOf("git", "rev-list") -> success(command, "5\t2\n")
        command.take(3) == listOf("git", "config", "--get") ->
            if (isRecorded && command.last().endsWith("taxilane-merged-pr")) success(command, "$tip $merge\n") else failure(command)
        command == listOf("git", "rev-parse", "HEAD^{commit}") -> success(command, "$tip\n")
        else -> null
    }

    private fun holder(dispatcher: CoroutineDispatcher = Dispatchers.Unconfined): ProjectWorktrees {
        val useCases = repository.useCases().copy(
            recordMergedPullRequest = {
                if (!it.worktree.isMain) lookups += it
                if (it.worktree.isMain) Result.success(false) else answer()
            },
        )
        return ProjectWorktrees(useCases, CoroutineScope(SupervisorJob() + dispatcher), ioDispatcher = dispatcher).also { it.refresh() }
    }

    private fun ProjectWorktrees.isMerged(): Boolean = (statuses.getValue(path) as WorktreeStatusState.Loaded).status.isMerged

    @Test
    fun `the status shows before GitHub answers and turns merged after it`() {
        val gitHub = CompletableDeferred<Result<Boolean>>()
        answer = { gitHub.await() }
        val holder = holder()

        assertFalse(holder.isMerged())
        assertTrue(holder.cleanupCandidates.isEmpty())

        isRecorded = true
        gitHub.complete(Result.success(true))

        assertTrue(holder.isMerged())
        assertEquals(listOf(path), holder.cleanupCandidates.map { it.path })
    }

    @Test
    fun `a branch GitHub knows nothing about keeps its status`() {
        val holder = holder()

        assertFalse(holder.isMerged())
        assertEquals(1, lookups.size)
    }

    @Test
    fun `a lookup that fails keeps the status without an error`() {
        answer = { Result.failure(IllegalStateException("git timed out")) }

        assertFalse(holder().isMerged())
    }

    @Test
    fun `an answer that arrives after a refresh still updates the worktree`() {
        val gitHub = CompletableDeferred<Result<Boolean>>()
        answer = { gitHub.await() }
        val holder = holder()
        answer = { Result.success(false) }
        holder.refresh()

        isRecorded = true
        gitHub.complete(Result.success(true))

        assertTrue(holder.isMerged())
    }

    @Test
    fun `an answer about a worktree no longer listed is discarded`() {
        val gitHub = CompletableDeferred<Result<Boolean>>()
        answer = { gitHub.await() }
        val holder = holder()
        repository.worktrees = emptyList()
        holder.refresh()

        isRecorded = true
        gitHub.complete(Result.success(true))

        assertFalse(path in holder.statuses)
    }
}

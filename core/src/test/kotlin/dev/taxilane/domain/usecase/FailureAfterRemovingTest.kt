package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeComposeProjectSource
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.model.ComposeProject
import dev.taxilane.domain.model.MainBranch
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class FailureAfterRemovingTest {

    private val config = ProjectConfig(
        baseRepositoryPath = "/home/dev/projects/main-repo",
        worktreesRoot = "/home/dev/projects",
        secretFiles = emptyList(),
    )
    private val mainBranch = MainBranch("develop", "origin/develop")
    private val first = worktree(1)
    private val second = worktree(2)
    private val third = worktree(3)
    private val missing = worktree(4).copy(isPrunable = true)

    private fun worktree(number: Int) = Worktree(path = "/home/dev/projects/TASK-$number", branch = "feature/TASK-$number")

    private fun timingOut(runsOutOfTime: (List<String>) -> Boolean) = FakeShellCommandExecutor { command ->
        if (runsOutOfTime(command)) throw CommandExecutionException.TimedOut(command, 10.seconds)
        success(command)
    }

    private fun timingOutAfterRemoving(path: String): FakeShellCommandExecutor {
        var removed = false
        return timingOut { command -> removed.also { if (command == listOf("git", "worktree", "remove", path)) removed = true } }
    }

    private fun composeOf(vararg worktrees: Worktree) =
        FakeComposeProjectSource(worktrees.map { ComposeProject(worktreeComposeProjectName(config.baseRepositoryPath, it.path), "running(1)", emptyList()) })

    @Test
    fun `a failure after removing still returns what was removed by a cleanup`() = runTest {
        val report = CleanUpWorktreesUseCase(config, timingOutAfterRemoving(first.path))(
            listOf(first, second, missing), mainBranch, deleteBranches = true,
        ).getOrThrow()

        assertEquals(listOf(first.path), report.removed)
        assertEquals(listOf(second.path, missing.path), report.failures.map { it.path })
        assertTrue(report.failures.all { "did not finish within 10s" in it.error.message })
        assertEquals(listOf(first.branch), report.keptBranches.map { it.name })
    }

    @Test
    fun `a failure after removing still returns what was removed with one worktree`() = runTest {
        listOf(false, true).forEach { forced ->
            val removal = RemoveWorktreeUseCase(config, timingOutAfterRemoving(first.path))(
                first.path, branchToDelete = first.branch, forceBranchDeletion = forced,
            ).getOrThrow()

            assertTrue("did not finish within 10s" in assertIs<BranchDeletion.KeptFailed>(removal.branch).reason)
        }
    }

    @Test
    fun `a branch that can't be checked is kept and the rest of the cleanup goes on`() = runTest {
        val compose = composeOf(first, second, third)
        val executor = timingOut { it.take(3) == listOf("git", "merge-base", "--is-ancestor") && it[3] == second.branch }

        val report = CleanUpWorktreesUseCase(config, executor, composeProjects = compose)(
            listOf(first, second, third), mainBranch, deleteBranches = true, downComposeProjects = true,
        ).getOrThrow()

        assertEquals(listOf(first.path, second.path, third.path), report.removed)
        val kept = report.keptBranches.single()
        assertEquals(second.branch, kept.name)
        assertTrue("did not finish within 10s" in assertIs<BranchDeletion.KeptFailed>(kept.outcome).reason)
        assertEquals(
            listOf(first.branch, third.branch),
            executor.executedCommands.filter { it.take(3) == listOf("git", "branch", "-D") }.map { it.last() },
        )
        assertEquals(3, report.composeDown?.takenDown?.size)
    }

    @Test
    fun `a branch failure without a message still says what it was`() = runTest {
        assertEquals(BranchDeletion.KeptFailed("java.lang.IllegalStateException"), keptOnFailure { throw IllegalStateException() })
    }

    @Test
    fun `a removal that runs out of time is a failure of its worktree`() = runTest {
        val report = CleanUpWorktreesUseCase(config, timingOut { it.last() == second.path })(
            listOf(first, second, third), mainBranch, deleteBranches = false,
        ).getOrThrow()

        assertEquals(listOf(first.path, third.path), report.removed)
        assertEquals(listOf(second.path), report.failures.map { it.path })
    }

    @Test
    fun `a prune that runs out of time is a failure of the missing worktrees`() = runTest {
        val report = CleanUpWorktreesUseCase(config, timingOut { it == listOf("git", "worktree", "prune") })(
            listOf(first, missing), mainBranch, deleteBranches = false,
        ).getOrThrow()

        assertEquals(listOf(first.path), report.removed)
        assertEquals(listOf(missing.path), report.failures.map { it.path })
    }
}

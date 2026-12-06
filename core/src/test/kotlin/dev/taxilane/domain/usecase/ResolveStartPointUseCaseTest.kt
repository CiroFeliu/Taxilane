package dev.taxilane.domain.usecase

import kotlin.test.assertTrue
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.failure
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.model.FetchedStartPoint
import dev.taxilane.domain.model.OriginComparison
import dev.taxilane.domain.model.OriginRelation
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ResolveStartPointUseCaseTest {

    @Test
    fun `resolves a ref to its commit in the given directory`() = runTest {
        val executor = FakeShellCommandExecutor { success(it, stdout = "abc123\n") }

        val commit = ResolveStartPointUseCase(executor)("/home/dev/projects/TASK-123", "HEAD").getOrThrow()

        assertEquals("abc123", commit)
        assertEquals(
            listOf("git", "rev-parse", "--verify", "--quiet", "HEAD^{commit}"),
            executor.executedCommands.single(),
        )
        assertEquals("/home/dev/projects/TASK-123", executor.workingDirectories.single())
    }

    @Test
    fun `fails when the ref doesn't name a commit`() = runTest {
        val executor = FakeShellCommandExecutor { failure(it, exitCode = 1, stderr = "") }

        val error = ResolveStartPointUseCase(executor)("/home/dev/projects/main-repo", "missing-branch").exceptionOrNull()

        assertEquals("missing-branch", assertIs<WorktreeError.StartPointNotFound>(error).ref)
    }

    @Test
    fun `rejects a ref that Git could read as an option`() = runTest {
        val executor = FakeShellCommandExecutor { success(it, stdout = "abc123\n") }

        val error = ResolveStartPointUseCase(executor)("/home/dev/projects/TASK-123", "--upload-pack=x").exceptionOrNull()

        assertEquals("--upload-pack=x", assertIs<WorktreeError.InvalidRef>(error).ref)
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `describes a commit by its short hash and subject`() = runTest {
        val executor = FakeShellCommandExecutor { success(it, stdout = "abc123 Add TASK-123\n") }

        val described = ResolveStartPointUseCase(executor).describe("/home/dev/projects/main-repo", "abc123")

        assertEquals("abc123 Add TASK-123", described)
        assertEquals(listOf("git", "log", "-1", "--format=%h %s", "abc123"), executor.executedCommands.single())
        assertEquals("/home/dev/projects/main-repo", executor.workingDirectories.single())
    }

    @Test
    fun `describes nothing when git fails or prints nothing`() = runTest {
        val failing = FakeShellCommandExecutor { failure(it, exitCode = 128, stderr = "") }
        val silent = FakeShellCommandExecutor { success(it, stdout = "\n") }

        assertNull(ResolveStartPointUseCase(failing).describe("/home/dev/projects/main-repo", "abc123"))
        assertNull(ResolveStartPointUseCase(silent).describe("/home/dev/projects/main-repo", "abc123"))
    }

    @Test
    fun `a ref git answers with nothing isn't a commit`() = runTest {
        val executor = FakeShellCommandExecutor { success(it, stdout = "\n") }

        assertIs<WorktreeError.StartPointNotFound>(ResolveStartPointUseCase(executor)("/home/dev/projects/main-repo", "empty").exceptionOrNull())
    }

    private fun repository(
        fullRef: String? = "refs/heads/develop",
        remote: String? = "remote1",
        ancestors: Set<Pair<String, String>> = emptySet(),
        local: String = "local1",
    ) = FakeShellCommandExecutor { command ->
        when {
            command.contains("--symbolic-full-name") -> fullRef?.let { success(command, stdout = "$it\n") } ?: failure(command, exitCode = 1, stderr = "")
            command.last() == "refs/remotes/origin/develop^{commit}" -> remote?.let { success(command, stdout = "$it\n") } ?: failure(command, exitCode = 1, stderr = "")
            command.getOrNull(1) == "merge-base" ->
                if (command[3] to command[4] in ancestors) success(command) else failure(command, exitCode = 1, stderr = "")
            else -> success(command, stdout = "$local\n")
        }
    }

    private suspend fun afterFetch(executor: FakeShellCommandExecutor, ref: String = "HEAD"): FetchedStartPoint =
        ResolveStartPointUseCase(executor).afterFetch("/home/dev/projects/main-repo", ref).getOrThrow()

    @Test
    fun `after a fetch a local branch behind origin starts at origin`() = runTest {
        val executor = repository(ancestors = setOf("local1" to "remote1"))

        val start = afterFetch(executor)

        assertEquals(FetchedStartPoint("remote1", OriginComparison("develop", "origin/develop", OriginRelation.BEHIND)), start)
        assertTrue(executor.executedCommands.contains(listOf("git", "merge-base", "--is-ancestor", "local1", "remote1")))
        assertTrue(executor.workingDirectories.all { it == "/home/dev/projects/main-repo" })
    }

    @Test
    fun `after a fetch a local branch ahead of origin keeps its commit`() = runTest {
        val start = afterFetch(repository(ancestors = setOf("remote1" to "local1")))

        assertEquals(FetchedStartPoint("local1", OriginComparison("develop", "origin/develop", OriginRelation.AHEAD)), start)
    }

    @Test
    fun `after a fetch a local branch diverged from origin keeps its commit`() = runTest {
        val start = afterFetch(repository())

        assertEquals(FetchedStartPoint("local1", OriginComparison("develop", "origin/develop", OriginRelation.DIVERGED)), start)
    }

    @Test
    fun `after a fetch a local branch equal to origin needs no comparison`() = runTest {
        val executor = repository(remote = "local1")

        assertEquals(FetchedStartPoint("local1"), afterFetch(executor))
        assertTrue(executor.executedCommands.none { it.getOrNull(1) == "merge-base" })
    }

    @Test
    fun `after a fetch a local branch without origin keeps its commit`() = runTest {
        assertEquals(FetchedStartPoint("local1"), afterFetch(repository(remote = null)))
    }

    @Test
    fun `after a fetch an origin ref git answers with nothing is ignored`() = runTest {
        assertEquals(FetchedStartPoint("local1"), afterFetch(repository(remote = "")))
    }

    @Test
    fun `after a fetch a ref that isn't a local branch keeps its commit`() = runTest {
        listOf("refs/remotes/origin/develop", "refs/tags/v1.0", "HEAD").forEach { fullRef ->
            val executor = repository(fullRef = fullRef)

            assertEquals(FetchedStartPoint("local1"), afterFetch(executor, "v1.0"), fullRef)
            assertTrue(executor.executedCommands.none { it.last() == "refs/remotes/origin/develop^{commit}" }, fullRef)
        }
    }

    @Test
    fun `after a fetch a ref git can't name keeps its commit`() = runTest {
        assertEquals(FetchedStartPoint("local1"), afterFetch(repository(fullRef = null), "abc123"))
    }

    @Test
    fun `after a fetch a comparison git can't answer keeps the local commit`() = runTest {
        val executor = FakeShellCommandExecutor { command ->
            when {
                command.contains("--symbolic-full-name") -> success(command, stdout = "refs/heads/develop\n")
                command.last() == "refs/remotes/origin/develop^{commit}" -> success(command, stdout = "remote1\n")
                command.getOrNull(1) == "merge-base" -> failure(command, exitCode = 128, stderr = "fatal: shallow")
                else -> success(command, stdout = "local1\n")
            }
        }

        assertEquals(FetchedStartPoint("local1"), afterFetch(executor))
        assertEquals(1, executor.executedCommands.count { it.getOrNull(1) == "merge-base" })
    }

    @Test
    fun `after a fetch a comparison that throws keeps the local commit`() = runTest {
        val executor = FakeShellCommandExecutor { command ->
            if (command.contains("--symbolic-full-name")) throw IllegalStateException("timed out") else success(command, stdout = "local1\n")
        }

        assertEquals(FetchedStartPoint("local1"), afterFetch(executor))
    }

    @Test
    fun `after a fetch an unknown ref still fails`() = runTest {
        val executor = FakeShellCommandExecutor { failure(it, exitCode = 1, stderr = "") }

        val error = ResolveStartPointUseCase(executor).afterFetch("/home/dev/projects/main-repo", "missing-branch").exceptionOrNull()

        assertEquals("missing-branch", assertIs<WorktreeError.StartPointNotFound>(error).ref)
        assertEquals(1, executor.executedCommands.size)
    }
}

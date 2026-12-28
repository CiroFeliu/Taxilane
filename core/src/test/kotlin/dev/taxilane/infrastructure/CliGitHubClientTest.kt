package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.model.MergedPullRequest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class CliGitHubClientTest {

    private val gh = "/opt/homebrew/bin/gh"
    private val worktree = "/projects/worktrees/TASK-1"

    private fun client(executor: FakeShellCommandExecutor, installed: Boolean = true) =
        CliGitHubClient(executor, findExecutable = { if (installed && it == "gh") gh else null })

    @Test
    fun `a branch's most recent pull request is looked up in the worktree`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, """[{"number":42}]""") }

        assertEquals(42, client(executor).pullRequestFor(worktree, "feature/TASK-1"))
        val command = listOf(gh, "pr", "list", "--head", "feature/TASK-1", "--state", "all", "--limit", "1", "--json", "number")
        assertEquals(listOf(command), executor.executedCommands)
        assertEquals(listOf<String?>(worktree), executor.workingDirectories)
        assertEquals(CommandTimeouts.LISTING, executor.timeouts[command])
    }

    @Test
    fun `a branch without pull requests has none`() = runTest {
        assertNull(client(FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "[]") }).pullRequestFor(worktree, "feature/TASK-1"))
    }

    @Test
    fun `an existing issue is found by its number`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, """{"number":7}""") }

        assertTrue(client(executor).issueExists(worktree, 7))
        assertEquals(listOf(listOf(gh, "issue", "view", "7", "--json", "number")), executor.executedCommands)
    }

    @Test
    fun `a failing gh, such as one not signed in, finds nothing`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, stderr = "To get started with GitHub CLI, please run: gh auth login") }

        assertNull(client(executor).pullRequestFor(worktree, "feature/TASK-1"))
        assertFalse(client(executor).issueExists(worktree, 7))
    }

    @Test
    fun `a lookup that times out finds nothing`() = runTest {
        val executor = FakeShellCommandExecutor { throw CommandExecutionException.TimedOut(it, 10.seconds) }

        assertNull(client(executor).pullRequestFor(worktree, "feature/TASK-1"))
    }

    @Test
    fun `without gh nothing runs`() = runTest {
        val executor = FakeShellCommandExecutor()

        assertNull(client(executor, installed = false).pullRequestFor(worktree, "feature/TASK-1"))
        assertFalse(client(executor, installed = false).issueExists(worktree, 7))
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `merged pull requests come with their commits and the commit they became`() = runTest {
        val (first, head, merge) = listOf("a", "b", "c").map { it.repeat(40) }
        val executor = FakeShellCommandExecutor {
            FakeShellCommandExecutor.success(it, """[{"headRefOid":"$head","commits":[{"oid":"$first"},{"oid":"$head"}],"mergeCommit":{"oid":"$merge"}}]""")
        }

        assertEquals(listOf(MergedPullRequest(setOf(first, head), merge)), client(executor).mergedPullRequests(worktree, "feature/TASK-1"))
        val command = listOf(
            gh, "pr", "list", "--head", "feature/TASK-1", "--state", "merged", "--limit", "10", "--json", "headRefOid,commits,mergeCommit",
        )
        assertEquals(listOf(command), executor.executedCommands)
        assertEquals(listOf<String?>(worktree), executor.workingDirectories)
        assertEquals(CommandTimeouts.LISTING, executor.timeouts[command])
    }

    @Test
    fun `having no merged pull request differs from not being able to ask`() = runTest {
        suspend fun answer(installed: Boolean = true, responder: (List<String>) -> CommandResult) =
            client(FakeShellCommandExecutor(responder), installed).mergedPullRequests(worktree, "b")

        assertEquals(emptyList(), answer { FakeShellCommandExecutor.success(it, "[]") })
        assertNull(answer { FakeShellCommandExecutor.failure(it, exitCode = 4) })
        assertNull(answer { throw CommandExecutionException.TimedOut(it, 10.seconds) })
        assertNull(answer { FakeShellCommandExecutor.success(it, "{}") })
        assertNull(answer(installed = false) { FakeShellCommandExecutor.success(it, "[]") })
    }

    @Test
    fun `ids that aren't commits are dropped`() = runTest {
        val merge = "c".repeat(64)
        suspend fun parsed(pullRequest: String) =
            client(FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "[$pullRequest]") }).mergedPullRequests(worktree, "b")

        listOf("1", "{}", """{"mergeCommit":null}""", """{"mergeCommit":{"oid":"--all"}}""", """{"mergeCommit":{"oid":null}}""", """{"mergeCommit":{"oid":[]}}""")
            .forEach { assertEquals(emptyList(), parsed(it), it) }
        val withoutCommits = listOf(MergedPullRequest(emptySet(), merge))
        assertEquals(withoutCommits, parsed("""{"mergeCommit":{"oid":"$merge"}}"""))
        assertEquals(withoutCommits, parsed("""{"headRefOid":"x","commits":[1,{"oid":"y"}],"mergeCommit":{"oid":"$merge"}}"""))
    }

    @Test
    fun `answers of the wrong shape find nothing`() = runTest {
        fun answering(stdout: String) = client(FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, stdout) })

        assertNull(answering("""{"number":1}""").pullRequestFor(worktree, "b"))
        assertNull(answering("""["x"]""").pullRequestFor(worktree, "b"))
        assertNull(answering("""[{"number":"x"}]""").pullRequestFor(worktree, "b"))
        assertNull(answering("""[{"number":{}}]""").pullRequestFor(worktree, "b"))
        assertFalse(answering("""[1]""").issueExists(worktree, 1))
        assertFalse(answering("not json").issueExists(worktree, 1))
        assertFalse(answering("""{"number":2}""").issueExists(worktree, 1))
        assertFalse(answering("""{}""").issueExists(worktree, 1))
    }
}

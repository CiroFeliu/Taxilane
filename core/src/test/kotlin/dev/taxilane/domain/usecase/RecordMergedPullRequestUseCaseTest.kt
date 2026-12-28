package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeGitHubClient
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.failure
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.model.Divergence
import dev.taxilane.domain.model.MainBranch
import dev.taxilane.domain.model.MergedPullRequest
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class RecordMergedPullRequestUseCaseTest {

    private val repository = "/projects/main-repo"
    private val worktree = Worktree(path = "/projects/TASK-1", branch = "feature/TASK-1")
    private val develop = MainBranch("develop", "origin/develop")
    private val epic = MainBranch("epic/redesign", "origin/epic/redesign")
    private val diverged = Divergence(ahead = 2, behind = 5)
    private val unmerged = WorktreeStatus(0, null, diverged, null)

    private val tip = "a".repeat(40)
    private val merge = "b".repeat(40)
    private val tips = mutableMapOf("refs/heads/feature/TASK-1" to tip, "origin/develop" to "d".repeat(40), "origin/epic/redesign" to "e".repeat(40))
    private val settings = mutableMapOf("branch.feature/TASK-1.remote" to "origin", "branch.feature/TASK-1.merge" to "refs/heads/feature/TASK-1")
    private val contained = mutableSetOf(merge to "origin/develop")
    private var writeSucceeds = true
    private var time = 0L

    private val remoteBranches = mutableSetOf<String>()
    private var writing = false

    private val executor = object : ScriptedShellCommandExecutor() {
        val executedCommands = mutableListOf<List<String>>()

        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
            executedCommands += command
            return if (command[1] == "config" && command[2] != "--get") write(command) else git(command)
        }

        private suspend fun write(command: List<String>): CommandResult {
            if (writing) return failure(command, exitCode = 255, stderr = "could not lock config file")
            writing = true
            delay(1.seconds)
            writing = false
            return git(command)
        }
    }
    private val gitHub = FakeGitHubClient(merged = { listOf(MergedPullRequest(setOf(tip), merge)) })
    private val record = RecordMergedPullRequestUseCase(executor, gitHub) { time }

    private fun git(command: List<String>): CommandResult = when {
        command[1] == "rev-parse" -> success(command, command.drop(2).joinToString("\n") { tips.getValue(it.removeSuffix("^{commit}")) })
        command[1] == "merge-base" -> if (command[3] to command[4] in contained) success(command) else failure(command)
        command[1] == "show-ref" -> if (command.last() in remoteBranches) success(command) else failure(command)
        command[2] == "--get" -> settings[command[3]]?.let { success(command, "$it\n") } ?: failure(command)
        writeSucceeds -> success(command).also { settings[command[2]] = command[3] }
        else -> failure(command, exitCode = 255)
    }

    private fun lookup(worktree: Worktree = this.worktree, status: WorktreeStatus = unmerged, base: MainBranch? = develop) =
        MergeLookup(worktree, status, develop, base)

    private suspend fun recorded(lookup: MergeLookup = lookup()): Boolean = record(repository, lookup).getOrThrow()

    private val written: String?
        get() = settings["branch.feature/TASK-1.taxilane-merged-pr"]

    @Test
    fun `a merged pull request holding the branch's last commit is recorded`() = runTest {
        assertTrue(recorded())

        assertEquals("$tip $merge", written)
        assertEquals(listOf(worktree.path to "feature/TASK-1"), gitHub.mergedLookups)
    }

    @Test
    fun `a branch ahead of its pull request or sharing only its name isn't recorded`() = runTest {
        gitHub.merged = { listOf(MergedPullRequest(setOf("c".repeat(40)), merge)) }

        assertFalse(recorded())
        assertEquals(null, written)
    }

    @Test
    fun `a pull request that got more commits on GitHub is recorded`() = runTest {
        gitHub.merged = { listOf(MergedPullRequest(setOf(tip, "c".repeat(40)), merge)) }

        assertTrue(recorded())
    }

    @Test
    fun `a branch without a merged pull request isn't recorded`() = runTest {
        gitHub.merged = { emptyList() }

        assertFalse(recorded())
    }

    @Test
    fun `among several merges the one a target contains is recorded`() = runTest {
        gitHub.merged = { listOf(MergedPullRequest(setOf(tip), "c".repeat(40)), MergedPullRequest(setOf(tip), merge)) }

        assertTrue(recorded())
        assertEquals("$tip $merge", written)
    }

    @Test
    fun `a merge into the recorded base is recorded`() = runTest {
        contained.clear()
        contained += merge to "origin/epic/redesign"

        assertTrue(recorded(lookup(base = epic)))
    }

    @Test
    fun `a merge into the recorded base is recorded in a repository without a main branch`() = runTest {
        contained += merge to "origin/epic/redesign"

        assertTrue(recorded(MergeLookup(worktree, unmerged, null, epic)))
    }

    @Test
    fun `GitHub is only asked about unmerged branches of unlocked linked worktrees that diverged`() = runTest {
        val lookups = listOf(
            lookup(worktree.copy(branch = null)),
            lookup(worktree.copy(isMain = true)),
            lookup(worktree.copy(isLocked = true)),
            lookup(status = unmerged.copy(mainBranchHoldsChanges = true, baseHoldsChanges = true)),
            lookup(status = WorktreeStatus(0, null, Divergence(ahead = 2, behind = 0), null)),
            lookup(status = WorktreeStatus(0, null, Divergence(ahead = 0, behind = 0), null)),
            lookup(status = WorktreeStatus(0, null, null, null)),
            MergeLookup(worktree, unmerged, null, null),
        )

        lookups.forEach { assertFalse(recorded(it), it.toString()) }
        assertTrue(gitHub.mergedLookups.isEmpty())
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `a branch without a published one isn't asked about until it has one`() = runTest {
        val configured = settings.toMap()
        listOf(emptyMap(), configured - "branch.feature/TASK-1.merge", configured + ("branch.feature/TASK-1.remote" to ".")).forEach {
            settings.clear()
            settings += it
            assertFalse(recorded(), it.toString())
        }
        assertTrue(gitHub.mergedLookups.isEmpty())

        settings += configured
        assertTrue(recorded())
    }

    @Test
    fun `the published name is the one asked about`() = runTest {
        settings["branch.feature/TASK-1.merge"] = "refs/heads/dev/login"

        recorded()

        assertEquals(listOf(worktree.path to "dev/login"), gitHub.mergedLookups)
    }

    @Test
    fun `refreshes ask once until the branch or a target moves`() = runTest {
        contained.clear()
        repeat(5) { assertFalse(recorded()) }
        assertEquals(1, gitHub.mergedLookups.size)

        contained += merge to "origin/develop"
        tips["origin/develop"] = "f".repeat(40)
        assertTrue(recorded())
        assertEquals(2, gitHub.mergedLookups.size)
    }

    @Test
    fun `a failed lookup stops the repository's lookups for ten minutes`() = runTest {
        gitHub.merged = { null }
        assertFalse(recorded())
        gitHub.merged = { listOf(MergedPullRequest(setOf(tip), merge)) }

        time = 10.minutes.inWholeMilliseconds - 1
        assertFalse(recorded())
        assertEquals(1, gitHub.mergedLookups.size)

        time = 10.minutes.inWholeMilliseconds
        assertTrue(recorded())
    }

    @Test
    fun `refreshing during a slow answer doesn't ask twice`() = runTest {
        val answer = CompletableDeferred<List<MergedPullRequest>>()
        gitHub.merged = { answer.await() }
        val first = async { recorded() }
        runCurrent()

        assertFalse(recorded())
        answer.complete(listOf(MergedPullRequest(setOf(tip), merge)))

        assertTrue(first.await())
        assertEquals(1, gitHub.mergedLookups.size)
    }

    private fun publishedBranches(count: Int): List<String> = (1..count).map { "feature/MANY-$it" }.onEach { branch ->
        tips["refs/heads/$branch"] = tip
        settings["branch.$branch.remote"] = "origin"
        settings["branch.$branch.merge"] = "refs/heads/$branch"
    }

    @Test
    fun `merges found at once are all recorded, one write at a time`() = runTest {
        val answers = publishedBranches(6).map { branch -> async { recorded(lookup(worktree.copy(branch = branch))) } }.awaitAll()

        assertTrue(answers.all { it })
    }

    @Test
    fun `a branch that tracks its base is asked about by its own name once pushed`() = runTest {
        settings["branch.feature/TASK-1.merge"] = "refs/heads/develop"
        assertFalse(recorded())
        assertTrue(gitHub.mergedLookups.isEmpty())

        remoteBranches += "refs/remotes/origin/feature/TASK-1"
        assertTrue(recorded())
        assertEquals(listOf(worktree.path to "feature/TASK-1"), gitHub.mergedLookups)
    }

    @Test
    fun `many branches wait for one round of failures`() = runTest {
        gitHub.merged = {
            delay(10.seconds)
            null
        }
        val answers = publishedBranches(20).map { branch -> async { recorded(lookup(worktree.copy(branch = branch))) } }.awaitAll()

        assertTrue(answers.none { it })
        assertEquals(4, gitHub.mergedLookups.size)
        assertEquals(10.seconds.inWholeMilliseconds, testScheduler.currentTime)
    }

    @Test
    fun `a cancelled lookup is asked again`() = runTest {
        gitHub.merged = { CompletableDeferred<List<MergedPullRequest>>().await() }
        val cancelled = launch { recorded() }
        runCurrent()
        cancelled.cancelAndJoin()
        gitHub.merged = { listOf(MergedPullRequest(setOf(tip), merge)) }

        assertTrue(recorded())
    }

    @Test
    fun `a merge that couldn't be written is tried again`() = runTest {
        writeSucceeds = false
        assertFalse(recorded())
        writeSucceeds = true

        assertTrue(recorded())
    }

    @Test
    fun `commits that can't be read ask nothing and a Git timeout is a failure`() = runTest {
        fun recordWith(responder: (List<String>) -> CommandResult) = RecordMergedPullRequestUseCase(FakeShellCommandExecutor(responder), gitHub) { time }

        assertFalse(recordWith { failure(it) }(repository, lookup()).getOrThrow())
        assertFalse(recordWith { success(it, "$tip\n") }(repository, lookup()).getOrThrow())
        assertTrue(recordWith { throw CommandExecutionException.TimedOut(it, 30.seconds) }(repository, lookup()).isFailure)
        assertTrue(gitHub.mergedLookups.isEmpty())
    }
}

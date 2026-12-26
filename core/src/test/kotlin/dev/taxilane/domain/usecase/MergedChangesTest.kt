package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.failure
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class MergedChangesTest {

    private val repository = "/home/dev/projects/main-repo"
    private val branch = "feature/TASK-123"
    private val forkPoint = listOf("git", "merge-base", "develop", branch)
    private val trees = listOf("git", "rev-parse", "--show-object-format", "--absolute-git-dir", "fork123^{tree}", "$branch^{tree}", "develop^{tree}")
    private val drivers = listOf("git", "config", "--null", "--name-only", "--get-regexp", "^merge\\..*\\.driver$")
    private val textMerge = "git merge-file -q --marker-size=%L %A %O %B || { test $? -lt 128 || cat %O > %A; exit 1; }"
    private fun mergeTreeIn(emptyTree: String, configured: List<String> = emptyList()) = listOf(
        "git", "--git-dir=.", "--attr-source=$emptyTree", "-c", "core.attributesFile=", "-c", "merge.renormalize=false", "-c", "merge.default=",
        "-c", "merge.union.driver=$textMerge", "-c", "merge.binary.driver=$textMerge",
    ) + configured.flatMap { listOf("-c", "$it=$textMerge") } + listOf("merge-tree", "--write-tree", "develop", branch)
    private val mergeTree = mergeTreeIn("4b825dc642cb6eb9a060e54bf8d69288fbee4904")
    private val rebaseCount = listOf("git", "rev-list", "--cherry-pick", "--right-only", "--count", "develop...$branch")
    private val squashCommit = listOf("git", "commit-tree", "$branch^{tree}", "-p", "fork123", "-m", "squash")
    private val squashCount = listOf("git", "rev-list", "--cherry-pick", "--right-only", "--count", "develop...squash456")
    private val olderGit: (List<String>) -> CommandResult = { c -> failure(c, exitCode = 129, stderr = "error: unknown option `write-tree'") }

    private fun executor(overrides: Map<List<String>, (List<String>) -> CommandResult>) = FakeShellCommandExecutor { command ->
        overrides[command]?.invoke(command) ?: when (command) {
            forkPoint -> success(command, "fork123\n")
            trees -> success(command, "sha1\n/home/dev/projects/main-repo/.git\nforkTree\nbranchTree\ntargetTree\n")
            drivers -> failure(command, exitCode = 1, stderr = "")
            mergeTree -> success(command, "targetTree\n")
            rebaseCount -> success(command, "2\n")
            squashCommit -> success(command, "squash456\n")
            squashCount -> success(command, "0\n")
            else -> failure(command)
        }
    }

    private fun olderGit(overrides: Map<List<String>, (List<String>) -> CommandResult> = emptyMap()) =
        executor(mapOf(mergeTree to olderGit) + overrides)

    private suspend fun holds(executor: FakeShellCommandExecutor) = holdsChangesOf(executor, repository, branch, "develop")

    @Test
    fun `a target whose files a merge of the branch wouldn't change holds its changes, without comparing every commit`() = runTest {
        val executor = executor(emptyMap())

        assertTrue(holds(executor))
        assertEquals(listOf(forkPoint, trees, drivers, mergeTree), executor.executedCommands)
        assertEquals(listOf<String?>(repository, repository, repository, "$repository/.git"), executor.workingDirectories)
    }

    @Test
    fun `the merge ignores the repository's attributes, whatever its object format`() = runTest {
        val sha256Tree = "6ef19b41225c5369f1c104d45d8d85efa9b057b53b14b4b9b939dd74decc5321"
        val sha256 = executor(
            mapOf(
                trees to { c -> success(c, "sha256\n/home/dev/projects/main-repo/.git\nforkTree\nbranchTree\ntargetTree\n") },
                mergeTreeIn(sha256Tree) to { c -> success(c, "targetTree\n") },
            ),
        )
        val unknown = executor(mapOf(trees to { c -> success(c, "future\n/home/dev/projects/main-repo/.git\nforkTree\nbranchTree\ntargetTree\n") }))

        assertTrue(holds(sha256))
        assertTrue(holds(unknown))
        assertTrue(unknown.executed(*mergeTree.toTypedArray()))
    }

    @Test
    fun `the merge replaces every configured driver with a text merge`() = runTest {
        val keys = listOf("merge.ours.driver", "merge.Two words.driver")
        val replaced = mergeTreeIn("4b825dc642cb6eb9a060e54bf8d69288fbee4904", keys)
        val executor = executor(
            mapOf(
                drivers to { c -> success(c, "merge.ours.driver\u0000merge.union.driver\u0000merge.Two words.driver\u0000merge.ours.driver\u0000") },
                replaced to { c -> success(c, "targetTree\n") },
            ),
        )

        assertTrue(holds(executor))
        assertEquals(listOf(forkPoint, trees, drivers, replaced), executor.executedCommands)
    }

    @Test
    fun `drivers that can't be listed or replaced read as not merged, without merging`() = runTest {
        val unlisted = executor(mapOf(drivers to { c -> failure(c, exitCode = 128) }))
        val irreplaceable = executor(mapOf(drivers to { c -> success(c, "merge.a=b.driver\u0000") }))

        listOf(unlisted, irreplaceable).forEach { executor ->
            assertFalse(holds(executor))
            assertEquals(listOf(forkPoint, trees, drivers), executor.executedCommands)
        }
    }

    @Test
    fun `a merge that takes too long reads as not merged, without comparing every commit`() = runTest {
        val executor = executor(mapOf(mergeTree to { c -> throw CommandExecutionException.TimedOut(c, 30.seconds) }))

        assertFalse(holds(executor))
        assertEquals(listOf(forkPoint, trees, drivers, mergeTree), executor.executedCommands)
    }

    @Test
    fun `a merge that would change the target's files means the target doesn't hold the changes`() = runTest {
        assertFalse(holds(executor(mapOf(mergeTree to { c -> success(c, "otherTree\n") }))))
        assertFalse(holds(executor(mapOf(mergeTree to { c -> success(c, "") }))))
    }

    @Test
    fun `a merge with conflicts means the target doesn't hold the changes`() = runTest {
        val executor = executor(mapOf(mergeTree to { c -> CommandResult(c, exitCode = 1, stdout = "conflictTree\n", stderr = "") }))

        assertFalse(holds(executor))
        assertEquals(listOf(forkPoint, trees, drivers, mergeTree), executor.executedCommands)
    }

    @Test
    fun `a branch whose whole change cancels out isn't merged, without merging`() = runTest {
        val executor = executor(mapOf(trees to { c -> success(c, "sha1\n/home/dev/projects/main-repo/.git\nsameTree\nsameTree\ntargetTree\n") }))

        assertFalse(holds(executor))
        assertEquals(listOf(forkPoint, trees), executor.executedCommands)
    }

    @Test
    fun `a missing fork point or unreadable trees read as not merged`() = runTest {
        assertFalse(holds(executor(mapOf(forkPoint to { c -> failure(c) }))))
        assertFalse(holds(executor(mapOf(forkPoint to { c -> success(c, "\n") }))))
        assertFalse(holds(executor(mapOf(trees to { c -> failure(c) }))))
        assertFalse(holds(executor(mapOf(trees to { c -> success(c, "sha1\n/home/dev/projects/main-repo/.git\nforkTree\nbranchTree\n") }))))
    }

    @Test
    fun `with a Git that can't merge trees, every commit having an equivalent in the target is a rebase merge`() = runTest {
        val executor = olderGit(mapOf(rebaseCount to { c -> success(c, "0\n") }))

        assertTrue(holds(executor))
        assertEquals(listOf(forkPoint, trees, drivers, mergeTree, rebaseCount), executor.executedCommands)
    }

    @Test
    fun `with a Git that can't merge trees, the whole change having an equivalent in the target is a squash merge`() = runTest {
        val executor = olderGit()

        assertTrue(holds(executor))
        assertEquals(listOf(forkPoint, trees, drivers, mergeTree, rebaseCount, squashCommit, squashCount), executor.executedCommands)
        assertEquals(SQUASH_COMMIT_ENVIRONMENT, executor.environments[squashCommit])
        assertEquals("@0 +0000", SQUASH_COMMIT_ENVIRONMENT["GIT_COMMITTER_DATE"])
    }

    @Test
    fun `with a Git that can't merge trees, a whole change without an equivalent isn't merged`() = runTest {
        assertFalse(holds(olderGit(mapOf(squashCount to { c -> success(c, "1\n") }))))
    }

    @Test
    fun `with a Git that can't merge trees, failed or unreadable counts read as not merged`() = runTest {
        assertTrue(holds(olderGit(mapOf(rebaseCount to { c -> failure(c) }))))
        assertTrue(holds(olderGit(mapOf(rebaseCount to { c -> success(c, "lots\n") }))))
        assertFalse(holds(olderGit(mapOf(squashCount to { c -> failure(c) }))))
        assertFalse(holds(olderGit(mapOf(squashCount to { c -> success(c, "") }))))
    }

    @Test
    fun `with a Git that can't merge trees, a missing squash commit reads as not merged`() = runTest {
        assertFalse(holds(olderGit(mapOf(squashCommit to { c -> failure(c) }))))
        assertFalse(holds(olderGit(mapOf(squashCommit to { c -> success(c, " ") }))))
    }
}

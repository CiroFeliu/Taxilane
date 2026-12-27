package dev.taxilane.infrastructure

import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.model.MainBranch
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.usecase.BranchDeletion
import dev.taxilane.domain.usecase.DeleteMergedBranchUseCase
import dev.taxilane.domain.usecase.ReadWorktreeStatusUseCase
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class MergedPullRequestsRealGitTest {

    private val folder: Path = createTempDirectory("merged-pull-requests").toRealPath()
    private val repository: Path = folder.resolve("repo")
    private val worktree = Worktree(path = folder.resolve("TASK-1").toString(), branch = "feature")
    private val develop = MainBranch("develop", "develop")
    private val executor = ProcessBuilderShellCommandExecutor(path = null)
    private val config = ProjectConfig(repository.toString(), folder.toString(), secretFiles = emptyList(), mainBranch = "develop")
    private val environment = mapOf(
        "GIT_CONFIG_GLOBAL" to Files.createFile(folder.resolve("empty-gitconfig")).toString(),
        "GIT_CONFIG_NOSYSTEM" to "1",
        "GIT_AUTHOR_NAME" to "Test",
        "GIT_AUTHOR_EMAIL" to "test@example.com",
        "GIT_COMMITTER_NAME" to "Test",
        "GIT_COMMITTER_EMAIL" to "test@example.com",
    )

    init {
        Files.createDirectories(repository)
        git("init", "--quiet", "--initial-branch", "develop")
        commit("initial")
        git("worktree", "add", "--quiet", "-b", "feature", worktree.path)
        commit("feature", worktree.path)
    }

    @AfterTest
    fun deleteFolder() {
        NioFileManager().deleteRecursively(folder.toString())
    }

    private fun git(vararg args: String, directory: String = repository.toString()): String {
        val result = runBlocking { executor.executeWithin(listOf("git", *args), 30.seconds, directory, environment) }
        assertTrue(result.isSuccess, "git ${args.joinToString(" ")}: ${result.stderr}")
        return result.stdout.trim()
    }

    private fun commit(content: String, directory: String = repository.toString()): String {
        Path.of(directory, "app.txt").writeText("$content\n")
        git("add", "--all", directory = directory)
        git("commit", "--quiet", "--allow-empty", "-m", "$content in ${Path.of(directory).fileName}", directory = directory)
        return tip("HEAD", directory)
    }

    private fun tip(ref: String, directory: String = repository.toString()): String = git("rev-parse", ref, directory = directory)

    private fun record(tip: String, merge: String) {
        git("config", "branch.feature.taxilane-merged-pr", "$tip $merge")
    }

    private fun mergedThenEditedAgain() {
        record(tip("feature"), commit("feature"))
        commit("edited again")
    }

    private fun readsAsMerged(base: MainBranch = develop): Boolean = runBlocking {
        ReadWorktreeStatusUseCase(executor, InMemoryFileManager())(worktree, develop, base).getOrThrow().isMerged
    }

    private fun deletion(): BranchDeletion {
        git("worktree", "remove", "--force", worktree.path)
        return runBlocking { DeleteMergedBranchUseCase(config, executor).outcome("feature").getOrThrow() }
    }

    @Test
    fun `a merged branch whose lines the target edited again reads as merged and is deleted`() {
        mergedThenEditedAgain()

        assertTrue(readsAsMerged())
        assertEquals(BranchDeletion.Deleted, deletion())
    }

    @Test
    fun `a merged branch whose conflicts were resolved differently reads as merged and is deleted`() {
        commit("other work")
        record(tip("feature"), commit("other work and feature"))

        assertTrue(readsAsMerged())
        assertEquals(BranchDeletion.Deleted, deletion())
    }

    @Test
    fun `without a recorded merge neither reads as merged`() {
        commit("feature")
        commit("edited again")

        assertFalse(readsAsMerged())
        assertEquals(BranchDeletion.KeptNotMerged, deletion())
    }

    @Test
    fun `a commit made after the merge keeps the branch`() {
        mergedThenEditedAgain()
        assertTrue(readsAsMerged())
        commit("work after the merge", worktree.path)

        assertFalse(readsAsMerged())
        assertEquals(BranchDeletion.KeptNotMerged, deletion())
    }

    @Test
    fun `a worktree that switched away since it was listed doesn't read as merged`() {
        mergedThenEditedAgain()
        git("switch", "--quiet", "--detach", directory = worktree.path)
        commit("detached work", worktree.path)

        assertFalse(readsAsMerged())
    }

    @Test
    fun `a merge the target doesn't contain yet keeps the branch`() {
        git("switch", "--quiet", "-c", "remote-develop")
        val merge = commit("feature")
        git("switch", "--quiet", "develop")
        commit("edited meanwhile")
        record(tip("feature"), merge)

        assertFalse(readsAsMerged())
        assertEquals(BranchDeletion.KeptNotMerged, deletion())
    }

    @Test
    fun `a merge into the recorded base counts for that base only`() {
        git("branch", "epic")
        commit("develop moves on")
        git("switch", "--quiet", "epic")
        record(tip("feature"), commit("feature"))
        commit("epic edits again")
        git("switch", "--quiet", "develop")

        assertFalse(readsAsMerged())
        assertTrue(readsAsMerged(MainBranch("epic", "epic")))
        git("config", "branch.feature.gh-merge-base", "epic")
        assertEquals(BranchDeletion.Deleted, deletion())
    }

    @Test
    fun `a record that can't be read keeps the branch`() {
        commit("feature")
        commit("edited again")
        listOf("nonsense", "${tip("feature")} --all", "${tip("feature")} ${tip("develop")} extra").forEach { value ->
            git("config", "branch.feature.taxilane-merged-pr", value)
            assertFalse(readsAsMerged(), value)
        }
        assertEquals(BranchDeletion.KeptNotMerged, deletion())
    }
}

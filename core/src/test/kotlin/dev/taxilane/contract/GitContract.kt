package dev.taxilane.contract

import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.usecase.ListWorktreesUseCase
import dev.taxilane.domain.usecase.branchAlreadyCheckedOutPath
import dev.taxilane.domain.usecase.parseWorktreeList
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

abstract class GitContract {

    abstract val executor: ShellCommandExecutor
    abstract val root: String
    open val environment: Map<String, String> = emptyMap()

    abstract fun repository(path: String, mainBranch: String)

    abstract fun branch(repository: String, name: String)

    abstract fun folder(path: String)

    data class Listed(val path: String, val branch: String?, val locked: Boolean)

    protected val base: String get() = "$root/repo"

    private fun at(name: String): String = "$root/$name"

    protected fun git(vararg args: String): CommandResult = gitIn(base, *args)

    private fun gitIn(directory: String, vararg args: String): CommandResult =
        runBlocking { executor.executeWithin(listOf("git", *args), 30.seconds, directory, environment) }

    private fun listed(): List<Listed> = parseWorktreeList(git("worktree", "list", "--porcelain").also { assertTrue(it.isSuccess, it.stderr) }.stdout)
        .map { Listed(it.path.replace('\\', '/').removePrefix(root.replace('\\', '/')), it.branch, it.isLocked) }

    @Test
    fun `the base repository is listed on its main branch`() {
        repository(base, "develop")
        assertEquals(listOf(Listed("/repo", "develop", false)), listed())
    }

    @Test
    fun `a worktree added on a new branch is listed with that branch`() {
        repository(base, "develop")
        assertTrue(git("worktree", "add", "-b", "feature/a", at("wt-a"), "develop").isSuccess)
        assertEquals(listOf(Listed("/repo", "develop", false), Listed("/wt-a", "feature/a", false)), listed())
        assertTrue(git("show-ref", "--verify", "--quiet", "refs/heads/feature/a").isSuccess)
    }

    @Test
    fun `a worktree of an existing branch and a detached one are listed as such`() {
        repository(base, "develop")
        branch(base, "existing")
        assertTrue(git("worktree", "add", at("wt-existing"), "existing").isSuccess)
        assertTrue(git("worktree", "add", "--detach", at("wt-detached"), "develop").isSuccess)
        assertEquals(
            listOf(Listed("/repo", "develop", false), Listed("/wt-detached", null, false), Listed("/wt-existing", "existing", false)),
            listed(),
        )
    }

    @Test
    fun `only a folder below the root of a checkout has a prefix`() {
        repository(base, "develop")
        assertTrue(git("worktree", "add", "-b", "feature/a", at("wt-a"), "develop").isSuccess)
        folder("$base/nested/app")
        assertEquals("", gitIn(base, "rev-parse", "--show-prefix").stdout.trim())
        assertEquals("", gitIn(at("wt-a"), "rev-parse", "--show-prefix").stdout.trim())
        assertEquals("nested/app/", gitIn("$base/nested/app", "rev-parse", "--show-prefix").stdout.trim())
    }

    @Test
    fun `listing the worktrees of a folder inside another repository fails naming the folder`() {
        repository(base, "develop")
        folder("$base/nested")
        val nested = ProjectConfig("$base/nested", "$root/worktrees", emptyList())
        val error = runBlocking { ListWorktreesUseCase(nested, executor)() }.exceptionOrNull()
        assertEquals("$base/nested", assertIs<WorktreeError.RepositoryNotFound>(error).path)
        assertEquals(1, runBlocking { ListWorktreesUseCase(nested.copy(baseRepositoryPath = base), executor)() }.getOrThrow().size)
    }

    @Test
    fun `a locked worktree is listed as locked`() {
        repository(base, "develop")
        assertTrue(git("worktree", "add", "-b", "locked", at("wt-locked"), "develop").isSuccess)
        assertTrue(git("worktree", "lock", at("wt-locked")).isSuccess)
        assertEquals(Listed("/wt-locked", "locked", true), listed().last())
    }

    @Test
    fun `a removed worktree is no longer listed`() {
        repository(base, "develop")
        assertTrue(git("worktree", "add", "-b", "gone", at("wt-gone"), "develop").isSuccess)
        assertTrue(git("worktree", "remove", at("wt-gone")).isSuccess)
        assertEquals(listOf(Listed("/repo", "develop", false)), listed())
    }

    @Test
    fun `show-ref and rev-parse know the branches that exist and reject the others`() {
        repository(base, "develop")
        branch(base, "known")
        assertTrue(git("show-ref", "--verify", "--quiet", "refs/heads/known").isSuccess)
        assertFalse(git("show-ref", "--verify", "--quiet", "refs/heads/unknown").isSuccess)
        assertTrue(git("rev-parse", "--verify", "known").isSuccess)
        assertTrue(git("rev-parse", "--verify", "HEAD").isSuccess)
        assertFalse(git("rev-parse", "--verify", "unknown").isSuccess)
    }

    @Test
    fun `a deleted branch no longer exists`() {
        repository(base, "develop")
        branch(base, "old")
        assertTrue(git("branch", "-D", "old").isSuccess)
        assertFalse(git("show-ref", "--verify", "--quiet", "refs/heads/old").isSuccess)
    }

    @Test
    fun `a recorded base branch is read back`() {
        repository(base, "develop")
        assertTrue(git("config", "branch.feature/a.gh-merge-base", "develop").isSuccess)
        assertEquals("develop", git("config", "--get", "branch.feature/a.gh-merge-base").stdout.trim())
        assertFalse(git("config", "--get", "branch.other.gh-merge-base").isSuccess)
        assertEquals("false", git("config", "--bool", "core.bare").stdout.trim())
    }

    @Test
    fun `adding a worktree of a branch another worktree has fails, and the domain reads where it is`() {
        repository(base, "develop")
        assertTrue(git("worktree", "add", "-b", "busy", at("wt-busy"), "develop").isSuccess)
        val second = git("worktree", "add", at("wt-again"), "busy")
        assertFalse(second.isSuccess)
        assertEquals("/wt-busy", branchAlreadyCheckedOutPath(second.stderr)?.replace('\\', '/')?.removePrefix(root.replace('\\', '/')))
    }
}

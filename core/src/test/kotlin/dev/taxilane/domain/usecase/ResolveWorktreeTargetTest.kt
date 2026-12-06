package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class ResolveWorktreeTargetTest {

    private val repository = "/home/dev/projects/main-repo"
    private val root = "/home/dev/projects/worktrees"
    private val config = ProjectConfig(baseRepositoryPath = repository, worktreesRoot = root, secretFiles = emptyList())
    private val main = Worktree(repository, "develop", isMain = true)
    private val task = Worktree("$root/TASK-123", "feature/TASK-123")
    private val other = Worktree("$root/TASK-456", "fix/TASK-456")
    private val worktrees = listOf(main, task, other)

    private fun resolve(target: String, listed: List<Worktree> = worktrees) =
        resolveWorktreeTarget(target, listed, config) { it.trimEnd('/') }

    @Test
    fun `resolves a path, a branch and a task id to the same worktree`() {
        assertEquals(task, resolve("$root/TASK-123"))
        assertEquals(task, resolve("$root/TASK-123/"))
        assertEquals(task, resolve("feature/TASK-123"))
        assertEquals(task, resolve("TASK-123"))
        assertEquals(other, resolve("TASK-456"))
    }

    @Test
    fun `refuses the main worktree by path or by branch`() {
        assertIs<WorktreeError.CannotRemoveMainWorktree>(assertFailsWith<WorktreeError> { resolve(repository) })
        assertIs<WorktreeError.CannotRemoveMainWorktree>(assertFailsWith<WorktreeError> { resolve("develop") })
    }

    @Test
    fun `fails for an unknown target without guessing`() {
        assertIs<WorktreeError.WorktreeTargetNotFound>(assertFailsWith<WorktreeError> { resolve("TASK-12") })
    }

    @Test
    fun `lists the candidates when a branch matches more than one worktree`() {
        val twin = Worktree("$root/TASK-124", "feature/TASK-123")

        val error = assertFailsWith<WorktreeError> { resolve("feature/TASK-123", worktrees + twin) }

        assertIs<WorktreeError.AmbiguousWorktreeTarget>(error)
        assertEquals(listOf(task.path, twin.path), error.candidates)
    }

    @Test
    fun `a blank target isn't a task id`() {
        assertFailsWith<WorktreeError.WorktreeTargetNotFound> { resolveWorktreeTarget(" ", worktrees, config) { it } }
        assertFailsWith<WorktreeError.WorktreeTargetNotFound> { resolveWorktreeTarget(" ", worktrees, config.copy(worktreesRoot = "")) { it } }
    }

    @Test
    fun `resolves a task id by folder name in a repository without a worktrees folder`() {
        val unregistered = config.copy(worktreesRoot = "")

        assertEquals(task, resolveWorktreeTarget("TASK-123", worktrees, unregistered) { it })
        assertEquals(other, findWorktreeTarget("TASK-456", worktrees, unregistered) { it })
    }

    @Test
    fun `resolves a task id to a worktree made by another tool outside the worktrees folder`() {
        val claude = Worktree("$repository/.claude/worktrees/TASK-789", "worktree-TASK-789")

        assertEquals(claude, resolve("TASK-789", worktrees + claude))
        assertEquals(claude, resolveWorktreeTarget("TASK-789", worktrees + claude, config.copy(worktreesRoot = "")) { it })
    }

    @Test
    fun `names a task id's folder as new does`() {
        val spaced = Worktree("/elsewhere/TASK-9-fix", "feature/TASK-9-fix")
        val slashed = Worktree("/elsewhere/team-TASK-10", "feature/team/TASK-10")
        val windows = Worktree("C:\\Users\\dev\\worktrees\\TASK-11", "feature/TASK-11")
        val listed = listOf(main, spaced, slashed, windows)
        val unregistered = config.copy(worktreesRoot = "")

        assertEquals(spaced, resolveWorktreeTarget(" TASK-9 fix ", listed, unregistered) { it })
        assertEquals(slashed, resolveWorktreeTarget("team/TASK-10", listed, unregistered) { it })
        assertEquals(windows, resolveWorktreeTarget("TASK-11", listed, unregistered) { it })
    }

    @Test
    fun `prefers the worktree in the worktrees folder over a same-named one elsewhere`() {
        val elsewhere = Worktree("$repository/.claude/worktrees/TASK-123", "worktree-TASK-123")

        assertEquals(task, resolve("TASK-123", worktrees + elsewhere))
    }

    @Test
    fun `lists the candidates when several folders elsewhere have the task id's name`() {
        val first = Worktree("/elsewhere/one/TASK-789", "a")
        val second = Worktree("/elsewhere/two/TASK-789", "b")

        val error = assertFailsWith<WorktreeError> { resolve("TASK-789", worktrees + first + second) }

        assertIs<WorktreeError.AmbiguousWorktreeTarget>(error)
        assertEquals(listOf(first.path, second.path), error.candidates)
    }

    @Test
    fun `prefers a live worktree over a stale entry with the task id's name`() {
        val live = Worktree("/elsewhere/TASK-789", "feature/TASK-789")
        val stale = Worktree("$repository/.claude/worktrees/TASK-789", "worktree-TASK-789", isPrunable = true)

        assertEquals(live, resolve("TASK-789", worktrees + stale + live))
        assertEquals(stale, resolve("TASK-789", worktrees + stale))
    }

    @Test
    fun `never matches the main worktree by its folder name`() {
        assertFailsWith<WorktreeError.WorktreeTargetNotFound> {
            resolveWorktreeTarget("main-repo", worktrees, config.copy(worktreesRoot = "")) { it }
        }
    }
}

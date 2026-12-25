package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeProvisioningRecordStore
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.failure
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.io.ProjectRepository
import dev.taxilane.domain.model.HerdrAppCheckout
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ProvisioningState
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HerdrAppWorktreeGitActionsTest {

    private val repository = "/home/dev/projects/main-repo"
    private val path = "/home/dev/.herdr/worktrees/main-repo/feature-login"
    private val project = Project("p1", "main-repo", ProjectConfig(repository, "/home/dev/projects/main-repo-worktrees", emptyList()))
    private val records = FakeProvisioningRecordStore()
    private val provisioned = mutableListOf<Pair<ProjectConfig, String>>()
    private var provisionFailure: Throwable? = null
    private var deletesBranches = false

    private fun actions(executor: FakeShellCommandExecutor, projects: ProjectRepository = FakeProjectRepository(listOf(project))) =
        HerdrAppWorktreeGitActions(executor, projects, records, ResolveRepositoryUseCase(executor), { deletesBranches }) { config, at ->
            provisioned += config to at
            provisionFailure?.let { Result.failure(it) } ?: Result.success("done")
        }

    private fun gitRepository(branch: String?) = FakeShellCommandExecutor { command ->
        when {
            "symbolic-ref" in command -> if (branch == null) failure(command) else success(command, "$branch\n")
            "--git-common-dir" in command -> success(command, "$repository/.git\nfalse\n")
            else -> success(command)
        }
    }

    @Test
    fun `branches are deleted only while the setting is on`() {
        val actions = actions(gitRepository("feature/login"))

        assertFalse(actions.deletesMergedBranches())
        deletesBranches = true
        assertTrue(actions.deletesMergedBranches())
    }

    @Test
    fun `a checkout is described by its branch and repository`() = runTest {
        assertEquals(HerdrAppCheckout(path, "feature/login", repository), actions(gitRepository("feature/login")).describe(path))
        assertEquals(HerdrAppCheckout(path, null, repository), actions(gitRepository(null)).describe(path))
    }

    @Test
    fun `a folder Git can't read is described without branch or repository`() = runTest {
        assertEquals(HerdrAppCheckout(path, null, null), actions(FakeShellCommandExecutor { failure(it) }).describe(path))
    }

    @Test
    fun `projects, provisioning and the marker come from the ports`() = runTest {
        val actions = actions(gitRepository("feature/login"))
        records.markProvisioned(path)

        assertEquals(listOf(project), actions.projects())
        assertEquals(ProvisioningState.DONE, actions.provisioningState(path))
        assertEquals(ProvisioningState.NONE, actions.provisioningState("/elsewhere"))
        assertTrue(actions.provision(project, path).isSuccess)
        assertEquals(listOf(project.config to path), provisioned)
    }

    @Test
    fun `a failed provisioning is passed on`() = runTest {
        provisionFailure = IllegalStateException("disk full")

        assertEquals("disk full", actions(gitRepository(null)).provision(project, path).exceptionOrNull()?.message)
    }

    @Test
    fun `an unreadable project list reads as no projects`() = runTest {
        val broken = object : ProjectRepository {
            override fun list(): List<Project> = error("unreadable")
            override fun save(project: Project) = Unit
            override fun delete(id: String) = Unit
        }

        assertEquals(emptyList(), actions(gitRepository(null), broken).projects())
    }

    @Test
    fun `a branch that no longer exists isn't deleted`() = runTest {
        val executor = FakeShellCommandExecutor { command -> if ("show-ref" in command) failure(command) else success(command) }

        assertNull(actions(executor).deleteMergedBranch(project, "feature/login").getOrThrow())
        assertFalse(executor.executedCommands.any { "branch" in it })
    }

    @Test
    fun `an existing branch goes through the merged branch deletion`() = runTest {
        val executor = FakeShellCommandExecutor { command -> success(command) }

        val outcome = actions(executor).deleteMergedBranch(project, "feature/login").getOrThrow()

        assertNotNull(outcome)
        assertTrue(executor.executed("git", "show-ref", "--verify", "--quiet", "refs/heads/feature/login"))
    }
}

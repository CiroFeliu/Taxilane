package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.ProjectRepository
import dev.taxilane.domain.io.ProvisioningRecordStore
import dev.taxilane.domain.model.HerdrAppCheckout
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ProvisioningState
import dev.taxilane.domain.model.runSuspendCatching

class HerdrAppWorktreeGitActions(
    private val executor: ShellCommandExecutor,
    private val projectRepository: ProjectRepository,
    private val records: ProvisioningRecordStore,
    private val resolveRepository: ResolveRepositoryUseCase,
    private val deletesBranches: () -> Boolean,
    private val provisionAt: suspend (ProjectConfig, String) -> Result<Any>,
) : HerdrAppWorktreeActions {

    override fun projects(): List<Project> = runSuspendCatching { projectRepository.list() }.getOrDefault(emptyList())

    override fun provisioningState(path: String): ProvisioningState = records.provisioningState(path)

    override suspend fun describe(path: String): HerdrAppCheckout {
        return HerdrAppCheckout(path, git(path, "symbolic-ref", "--short", "-q", "HEAD"), resolveRepository(path).getOrNull())
    }

    override suspend fun provision(project: Project, path: String): Result<Unit> = provisionAt(project.config, path).map { }

    override suspend fun deleteMergedBranch(project: Project, branch: String): Result<BranchDeletion?> {
        if (git(project.config.baseRepositoryPath, "show-ref", "--verify", "--quiet", "refs/heads/$branch") == null) return Result.success(null)
        return DeleteMergedBranchUseCase(project.config, executor).outcome(branch)
    }

    override fun deletesMergedBranches(): Boolean = deletesBranches()

    private suspend fun git(directory: String, vararg args: String): String? {
        val result = executor.executeWithin(listOf("git", *args), CommandTimeouts.GIT_READ, directory)
        return result.stdout.trim().takeIf { result.isSuccess }
    }
}

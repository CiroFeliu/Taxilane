package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.ComposeProjectRegistry
import dev.taxilane.domain.io.ComposeProjectSource
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching

data class WorktreeRemoval(
    val herdrFailure: WorktreeError? = null,
    val branch: BranchDeletion? = null,
    val headlessAppFailure: WorktreeError? = null,
    val orcaFailure: WorktreeError? = null,
    val herdrAppFailure: WorktreeError? = null,
    val poolReleaseFailures: List<WorktreeError> = emptyList(),
    val avds: AvdDeletion = AvdDeletion(),
    val compose: ComposeTeardown? = null,
)

class RemoveWorktreeUseCase(
    private val config: ProjectConfig,
    private val executor: ShellCommandExecutor,
    private val closeHerdrWorkspaces: CloseHerdrWorkspacesUseCase? = null,
    private val fileManager: FileManager? = null,
    stopHeadlessApp: StopHeadlessAppUseCase? = null,
    releaseDesktopTurn: ReleaseDesktopTurnUseCase? = null,
    private val closeOrcaTerminals: CloseOrcaTerminalsUseCase? = null,
    releasePhysicalDevices: ReleasePhysicalDeviceUseCase? = null,
    releaseCustomPools: ReleaseCustomPoolUseCase? = null,
    removeAvds: WorktreeAvdRemoval? = null,
    composeProjects: ComposeProjectSource? = null,
    composeRegistry: ComposeProjectRegistry? = null,
    private val closeHerdrAppSpaces: CloseHerdrAppSpacesUseCase = CloseHerdrAppSpacesUseCase(HerdrAppClient.NONE, recordRemoval = {}, onUnrecorded = { _, _ -> }),
) {
    private val folderRemoval = WorktreeFolderRemoval(
        config, executor, fileManager, closeHerdrWorkspaces, stopHeadlessApp, releaseDesktopTurn, closeOrcaTerminals, releasePhysicalDevices, releaseCustomPools,
        removeAvds, closeHerdrAppSpaces,
    )
    private val composeTeardown = WorktreeComposeTeardown(config, composeProjects, composeRegistry, worktreePathsOf(config, executor))

    suspend operator fun invoke(
        worktreePath: String,
        branchToDelete: String? = null,
        force: Boolean = false,
        forceBranchDeletion: Boolean = false,
        downComposeProject: Boolean = false,
        removeComposeVolumes: Boolean = false,
    ): Result<WorktreeRemoval> = runSuspendCatching {
        val workspaces = closeHerdrWorkspaces?.openWorkspaces(listOf(worktreePath)).orEmpty()
        val orcaTerminals = closeOrcaTerminals?.withTerminals(listOf(worktreePath)).orEmpty()
        val appHolders = closeHerdrAppSpaces.holders(listOf(worktreePath))
        val closing = folderRemoval.remove(worktreePath, force, workspaces[worktreePath], worktreePath in orcaTerminals, appHolders[worktreePath])
        val remaining = if (closing.closedWorkspace) emptyMap() else workspaces
        val closeFailure = closeHerdrWorkspaces?.close(remaining, listOf(worktreePath)).orEmpty().firstOrNull()
        val herdrFailure = if (closeFailure != null) closeFailure.error else closing.failure
        val orcaFailure = closing.orcaFailure
            ?: if (closing.closedOrcaTerminals) null else closeOrcaTerminals?.close(orcaTerminals, listOf(worktreePath)).orEmpty().firstOrNull()?.error
        val appFailure = closing.herdrAppFailure
            ?: if (closing.closedHerdrAppSpaces) null else closeHerdrAppSpaces.close(appHolders, listOf(worktreePath)).firstOrNull()?.error
        val compose = if (downComposeProject) composeTeardown(listOf(worktreePath), removeComposeVolumes) else null
        val branch = branchToDelete?.let { keptOnFailure { deleteBranch(it, forceBranchDeletion) } }
        WorktreeRemoval(herdrFailure, branch, closing.headlessAppFailure, orcaFailure, appFailure, closing.poolReleaseFailures, closing.avds, compose)
    }

    private suspend fun deleteBranch(branch: String, forced: Boolean): BranchDeletion {
        if (isOptionLikeRef(branch)) return BranchDeletion.KeptFailed(WorktreeError.InvalidRef(branch).message)
        if (forced) return forceDeleteBranch(executor, config, branch)
        val mainBranch = ResolveMainBranchUseCase(config, executor)().getOrNull()
        return deleteBranchIfContained(executor, config, branch, mainBranch)
    }
}

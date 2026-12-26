package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.ComposeProjectRegistry
import dev.taxilane.domain.io.ComposeProjectSource
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.model.ComposeDownReport
import dev.taxilane.domain.model.ComposeLeftoversReport
import dev.taxilane.domain.model.MainBranch
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.WorktreeStatus
import dev.taxilane.domain.model.runSuspendCatching
import kotlin.coroutines.cancellation.CancellationException

data class CleanupReport(
    val removed: List<String>,
    val keptBranches: List<KeptBranch>,
    val failures: List<CleanupFailure>,
    val herdrFailures: List<CleanupFailure> = emptyList(),
    val orcaFailures: List<CleanupFailure> = emptyList(),
    val herdrAppFailures: List<CleanupFailure> = emptyList(),
    val headlessAppFailures: List<CleanupFailure> = emptyList(),
    val poolReleaseFailures: List<CleanupFailure> = emptyList(),
    val deletedAvds: List<String> = emptyList(),
    val avdFailures: List<CleanupFailure> = emptyList(),
    val composeDown: ComposeDownReport? = null,
    val composeUnavailable: String? = null,
    val composeResources: ComposeLeftoversReport? = null,
)

data class KeptBranch(val name: String, val outcome: BranchDeletion)

data class CleanupFailure(val path: String, val error: WorktreeError)

data class CleanupSelection(
    val candidates: List<Worktree>,
    val keptForRunningAgent: Map<Worktree, List<RunningAgent>> = emptyMap(),
)

fun selectCleanup(
    worktrees: List<Worktree>,
    statuses: Map<String, WorktreeStatus>,
    runningAgents: Map<String, List<RunningAgent>>?,
): CleanupSelection {
    val qualifying = worktrees.filter { worktree ->
        !worktree.isMain && !worktree.isLocked && (worktree.isPrunable || statuses[worktree.path].isCleanAndMerged())
    }
    fun agentsIn(worktree: Worktree): List<RunningAgent> = runningAgents?.get(worktree.path).orEmpty()
    val (kept, candidates) = qualifying.partition { !it.isPrunable && agentsIn(it).isNotEmpty() }
    return CleanupSelection(candidates, kept.associateWith(::agentsIn))
}

fun selectCleanupCandidates(
    worktrees: List<Worktree>,
    statuses: Map<String, WorktreeStatus>,
    runningAgents: Map<String, List<RunningAgent>>? = null,
): List<Worktree> = selectCleanup(worktrees, statuses, runningAgents).candidates

private fun WorktreeStatus?.isCleanAndMerged(): Boolean =
    this != null && isMerged && uncommittedChanges == 0

class CleanUpWorktreesUseCase(
    private val config: ProjectConfig,
    private val executor: ShellCommandExecutor,
    private val closeHerdrWorkspaces: CloseHerdrWorkspacesUseCase? = null,
    composeProjects: ComposeProjectSource? = null,
    fileManager: FileManager? = null,
    composeRegistry: ComposeProjectRegistry? = null,
    stopHeadlessApp: StopHeadlessAppUseCase? = null,
    releaseDesktopTurn: ReleaseDesktopTurnUseCase? = null,
    private val closeOrcaTerminals: CloseOrcaTerminalsUseCase? = null,
    releasePhysicalDevices: ReleasePhysicalDeviceUseCase? = null,
    releaseCustomPools: ReleaseCustomPoolUseCase? = null,
    private val removeAvds: WorktreeAvdRemoval? = null,
    private val closeHerdrAppSpaces: CloseHerdrAppSpacesUseCase = CloseHerdrAppSpacesUseCase(HerdrAppClient.NONE, recordRemoval = {}, onUnrecorded = { _, _ -> }),
) {
    private val folderRemoval = WorktreeFolderRemoval(
        config, executor, fileManager, closeHerdrWorkspaces, stopHeadlessApp, releaseDesktopTurn, closeOrcaTerminals, releasePhysicalDevices, releaseCustomPools,
        removeAvds, closeHerdrAppSpaces,
    )
    private val composeTeardown = WorktreeComposeTeardown(config, composeProjects, composeRegistry)

    suspend operator fun invoke(
        candidates: List<Worktree>,
        mainBranch: MainBranch?,
        deleteBranches: Boolean,
        downComposeProjects: Boolean = false,
        removeComposeVolumes: Boolean = false,
    ): Result<CleanupReport> = runSuspendCatching {
        val workspaces = closeHerdrWorkspaces?.openWorkspaces(candidates.map { it.path }).orEmpty()
        val orcaTerminals = closeOrcaTerminals?.withTerminals(candidates.filterNot { it.isPrunable }.map { it.path }).orEmpty()
        val appHolders = closeHerdrAppSpaces.holders(candidates.filterNot { it.isPrunable }.map { it.path })
        val keptBranches = mutableListOf<KeptBranch>()
        val failures = mutableListOf<CleanupFailure>()

        val removedWorktrees = mutableListOf<Worktree>()
        val closedWorkspacePaths = mutableSetOf<String>()
        val herdrFailures = mutableListOf<CleanupFailure>()
        val closedOrcaPaths = mutableSetOf<String>()
        val orcaFailures = mutableListOf<CleanupFailure>()
        val closedAppPaths = mutableSetOf<String>()
        val appFailures = mutableListOf<CleanupFailure>()
        val headlessAppFailures = mutableListOf<CleanupFailure>()
        val poolReleaseFailures = mutableListOf<CleanupFailure>()
        val deletedAvds = mutableListOf<String>()
        val avdFailures = mutableListOf<CleanupFailure>()

        candidates.filterNot { it.isPrunable }.forEach { worktree ->
            try {
                val closing = folderRemoval.remove(worktree.path, force = false, workspaces[worktree.path], worktree.path in orcaTerminals, appHolders[worktree.path])
                if (closing.closedHerdrAppSpaces || closing.herdrAppFailure != null) closedAppPaths += worktree.path
                closing.herdrAppFailure?.let { appFailures += CleanupFailure(worktree.path, it) }
                if (closing.closedWorkspace) closedWorkspacePaths += worktree.path
                if (closing.closedOrcaTerminals || closing.orcaFailure != null) closedOrcaPaths += worktree.path
                closing.orcaFailure?.let { orcaFailures += CleanupFailure(worktree.path, it) }
                closing.failure?.let { herdrFailures += CleanupFailure(worktree.path, it) }
                closing.headlessAppFailure?.let { headlessAppFailures += CleanupFailure(worktree.path, it) }
                poolReleaseFailures += closing.poolReleaseFailures.map { CleanupFailure(worktree.path, it) }
                deletedAvds += closing.avds.deleted
                avdFailures += closing.avds.failures.map { CleanupFailure(worktree.path, it) }
                removedWorktrees += worktree
            } catch (error: CancellationException) {
                throw error
            } catch (error: WorktreeError) {
                failures += CleanupFailure(worktree.path, error)
            } catch (error: CommandExecutionException) {
                failures += CleanupFailure(worktree.path, error.toGitFailure())
            }
        }

        val missing = candidates.filter { it.isPrunable }
        if (missing.isNotEmpty()) {
            val pruneFailure = pruneFailure()
            if (pruneFailure == null) {
                removedWorktrees += missing
                removeAvds?.let { avdRemoval ->
                    missing.forEach { worktree ->
                        val avds = avdRemoval.delete(config, avdRemoval.beforeRemoving(config, worktree.path))
                        deletedAvds += avds.deleted
                        avdFailures += avds.failures.map { CleanupFailure(worktree.path, it) }
                    }
                }
            } else {
                failures += missing.map { CleanupFailure(it.path, pruneFailure) }
            }
        }

        herdrFailures += closeHerdrWorkspaces?.close(workspaces, removedWorktrees.map { it.path }.filter { it !in closedWorkspacePaths }).orEmpty()
        orcaFailures += closeOrcaTerminals?.close(orcaTerminals, removedWorktrees.map { it.path }.filter { it !in closedOrcaPaths }).orEmpty()
        appFailures += closeHerdrAppSpaces.close(appHolders, removedWorktrees.map { it.path }.filter { it !in closedAppPaths })

        if (deleteBranches) {
            removedWorktrees.mapNotNull { it.branch }.forEach { branch ->
                val outcome = keptOnFailure { deleteBranchIfContained(executor, config, branch, mainBranch) }
                if (outcome != BranchDeletion.Deleted) keptBranches += KeptBranch(branch, outcome)
            }
        }

        val compose = if (downComposeProjects) composeTeardown(removedWorktrees.map { it.path }, removeComposeVolumes) else null

        CleanupReport(
            removed = removedWorktrees.map { it.path },
            keptBranches = keptBranches,
            failures = failures,
            herdrFailures = herdrFailures,
            orcaFailures = orcaFailures,
            herdrAppFailures = appFailures,
            headlessAppFailures = headlessAppFailures,
            poolReleaseFailures = poolReleaseFailures,
            deletedAvds = deletedAvds,
            avdFailures = avdFailures,
            composeDown = compose?.down,
            composeUnavailable = compose?.unavailable,
            composeResources = compose?.resources,
        )
    }

    private suspend fun pruneFailure(): WorktreeError? = try {
        git("worktree", "prune").takeUnless { it.isSuccess }?.toError()
    } catch (error: CommandExecutionException) {
        error.toGitFailure()
    }

    private suspend fun git(vararg args: String) =
        executor.executeWithin(listOf("git", *args), CommandTimeouts.LOCAL_WORK, workingDirectory = config.baseRepositoryPath)

    private fun CommandResult.toError() =
        WorktreeError.GitCommandFailed(command, exitCode, stderr)

    private fun CommandExecutionException.toGitFailure(): WorktreeError =
        WorktreeError.GitCommandFailed(command, NO_EXIT_CODE, message, cause = this)

    private companion object {
        const val NO_EXIT_CODE = -1
    }
}

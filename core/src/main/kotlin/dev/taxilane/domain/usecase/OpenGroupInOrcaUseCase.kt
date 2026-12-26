package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.OrcaOpening
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.WorktreeGroup
import dev.taxilane.domain.model.groupMemberSessionName
import dev.taxilane.domain.model.multirepoSessionName
import dev.taxilane.domain.model.runSuspendCatching

data class GroupOrcaOpening(val alias: String, val path: String, val result: Result<OrcaOpening>)

class OpenGroupInOrcaUseCase(
    private val orca: OrcaClient,
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val launcher: OrcaAgentLauncher,
    private val usesPowerShell: Boolean = HostOs.current().isWindows,
    private val runningEmulator: suspend (ProjectConfig, String) -> String? = { _, _ -> null },
    private val runningSimulator: suspend (ProjectConfig, String) -> String? = { _, _ -> null },
) {
    suspend operator fun invoke(group: WorktreeGroup): Result<List<GroupOrcaOpening>> {
        val failure = if (orca.isInstalled()) launcher.closedFailure() else WorktreeError.OrcaNotInstalled
        if (failure != null) return Result.failure(failure)
        return Result.success(
            group.worktrees.map { member ->
                val open = OpenWorktreeInOrcaUseCase(
                    member.config,
                    orca,
                    resolveEnvironment,
                    launcher,
                    usesPowerShell,
                    runningEmulator = { path -> runningEmulator(member.config, path) },
                    runningSimulator = { path -> runningSimulator(member.config, path) },
                )
                val opening = open(member.worktree, member.config.agentLaunchConfig, groupMemberSessionName(member.alias, group.title))
                GroupOrcaOpening(member.alias, member.worktree.path, opening)
            },
        )
    }
}

class OpenMultirepoAgentInOrcaUseCase(
    private val orca: OrcaClient,
    private val launcher: OrcaAgentLauncher,
) {
    suspend operator fun invoke(multirepo: Multirepo): Result<OrcaOpening> = runSuspendCatching {
        launcher.ensureRunning()
        val folder = multirepo.folder
        val workspace = folderWorkspace(multirepo)
        val agent = multirepo.agent
        val sessionName = multirepoSessionName(multirepo)
        launcher.useLiveAgent(workspace, folder, sessionName)
            ?: launcher.start(workspace, folder, agent.resolvedCommand(), agent.displayName, sessionName)
    }

    private suspend fun folderWorkspace(multirepo: Multirepo): OrcaWorkspace {
        val rows = orca.agentsByWorktree().filter { launcher.samePath(it.path, multirepo.folder) }
        val chosen = rows.firstOrNull { it.agents.isNotEmpty() } ?: rows.firstOrNull()
        if (chosen != null) return chosen.workspace
        if (!multirepo.folderIsRepository) throw WorktreeError.OrcaMultirepoFolderNotOpen(multirepo.folder)
        launcher.registeredRepo(multirepo.folder)
        return OrcaWorkspace.Worktree(multirepo.folder)
    }
}

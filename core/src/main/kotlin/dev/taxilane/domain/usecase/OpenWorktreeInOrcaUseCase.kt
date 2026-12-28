package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.EnvironmentCommand
import dev.taxilane.domain.model.OrcaOpening
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.projectDefaultsFor
import dev.taxilane.domain.model.worktreeSessionName
import dev.taxilane.domain.model.runSuspendCatching

class OpenWorktreeInOrcaUseCase(
    private val config: ProjectConfig,
    private val orca: OrcaClient,
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val launcher: OrcaAgentLauncher,
    private val usesPowerShell: Boolean,
    private val devices: OrcaDeviceLookups,
) {
    suspend operator fun invoke(
        worktree: Worktree,
        agent: AgentLaunchConfig = config.agentLaunchConfig,
        sessionName: String = worktreeSessionName(projectDefaultsFor(config.baseRepositoryPath).name, worktree),
        newSession: Boolean = false,
    ): Result<OrcaOpening> = runSuspendCatching {
        launcher.ensureRunning()
        val repo = launcher.registeredRepo(config.baseRepositoryPath)
        if (orca.worktrees(repo.id).none { launcher.samePath(it.path, worktree.path) }) orca.showExternalWorktrees(repo.id)
        val workspace = OrcaWorkspace.Worktree(worktree.path)
        val live = if (newSession) null else launcher.useLiveAgent(workspace, worktree.path, sessionName)
        if (live != null) {
            return@runSuspendCatching if (launcher.takesFocus) showRunningDevice(workspace, worktree.path).applyTo(live) else live
        }

        val variables = resolveEnvironment(config.baseRepositoryPath, worktree.path).getOrThrow().variables
        val opening = launcher.start(workspace, worktree.path, agent.resolvedCommand(), agent.displayName, sessionName) { named ->
            if (usesPowerShell) EnvironmentCommand.powershell(variables, named) else EnvironmentCommand.posix(variables, named)
        }
        showRunningDevice(workspace, worktree.path).applyTo(opening)
    }

    private suspend fun showRunningDevice(workspace: OrcaWorkspace, worktreePath: String): ShownDevices {
        val serial = runSuspendCatching { devices.runningEmulator(config, worktreePath) }.getOrNull()
        val udid = runSuspendCatching { devices.runningSimulator(config, worktreePath) }.getOrNull()
        val physical = runSuspendCatching { devices.heldPhysicalDevice(worktreePath) }.getOrNull()
        return when {
            udid != null && (serial != null || physical != null) && !keepsReplacedSimulator() -> ShownDevices(skipped = true)
            physical != null -> ShownDevices(physicalDevice = attached(workspace, physical))
            serial != null -> ShownDevices(emulator = attached(workspace, serial))
            udid != null -> ShownDevices(simulator = attached(workspace, udid))
            else -> ShownDevices()
        }
    }

    private suspend fun keepsReplacedSimulator(): Boolean =
        runSuspendCatching { orca.status().keepsReplacedSimulator }.getOrDefault(false)

    private suspend fun attached(workspace: OrcaWorkspace, device: String): String? =
        runSuspendCatching { orca.attachEmulator(workspace, device, focus = false) }.map { device }.getOrNull()

    private data class ShownDevices(
        val emulator: String? = null,
        val simulator: String? = null,
        val skipped: Boolean = false,
        val physicalDevice: String? = null,
    ) {
        fun applyTo(opening: OrcaOpening): OrcaOpening =
            opening.copy(emulator = emulator, simulator = simulator, devicesSkipped = skipped, physicalDevice = physicalDevice)
    }
}

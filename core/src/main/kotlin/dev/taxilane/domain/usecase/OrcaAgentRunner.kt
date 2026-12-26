package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.AgentRunner
import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.GroupRunnerOpening
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.OrcaOpening
import dev.taxilane.domain.model.OrcaOutcome
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.RunnerOutcome
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeGroup

class OrcaAgentRunner(
    private val orca: OrcaClient,
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val launcher: OrcaAgentLauncher = OrcaAgentLauncher(orca),
    private val usesPowerShell: Boolean = HostOs.current().isWindows,
    private val runningEmulator: suspend (ProjectConfig, String) -> String? = { _, _ -> null },
    private val runningSimulator: suspend (ProjectConfig, String) -> String? = { _, _ -> null },
    private val heldPhysicalDevice: suspend (String) -> String? = { null },
) : AgentRunner {

    override val id: RunnerId = RunnerId.ORCA

    override fun isInstalled(): Boolean = orca.isInstalled()

    suspend fun open(config: ProjectConfig, worktree: Worktree, agent: AgentLaunchConfig, newSession: Boolean): Result<OrcaOpening> =
        OpenWorktreeInOrcaUseCase(
            config,
            orca,
            resolveEnvironment,
            launcher,
            usesPowerShell,
            runningEmulator = { path -> runningEmulator(config, path) },
            runningSimulator = { path -> runningSimulator(config, path) },
            heldPhysicalDevice = heldPhysicalDevice,
        )(worktree, agent, newSession = newSession)

    override suspend fun openWorktree(config: ProjectConfig, worktree: Worktree, agent: AgentLaunchConfig, newSession: Boolean): Result<RunnerOpening> =
        open(config, worktree, agent, newSession).map { it.toRunnerOpening() }

    override suspend fun openGroup(group: WorktreeGroup): Result<List<GroupRunnerOpening>> =
        OpenGroupInOrcaUseCase(orca, resolveEnvironment, launcher, usesPowerShell, runningEmulator, runningSimulator)(group).map { openings ->
            openings.map { opening -> GroupRunnerOpening(opening.alias, opening.path, opening.result.map { it.toRunnerOpening() }) }
        }

    override suspend fun openMultirepoAgent(multirepo: Multirepo): Result<RunnerOpening> =
        OpenMultirepoAgentInOrcaUseCase(orca, launcher)(multirepo).map { it.toRunnerOpening() }
}

fun OrcaOpening.toRunnerOpening(): RunnerOpening =
    RunnerOpening(RunnerId.ORCA, outcome.toRunnerOutcome(), terminalHandle, agent, sessionName, emulator, simulator, devicesSkipped, physicalDevice)

fun OrcaOutcome.toRunnerOutcome(): RunnerOutcome = when (this) {
    OrcaOutcome.STARTED_AGENT -> RunnerOutcome.STARTED_AGENT
    OrcaOutcome.FOCUSED -> RunnerOutcome.FOCUSED
    OrcaOutcome.ALREADY_OPEN -> RunnerOutcome.ALREADY_OPEN
}

package dev.taxilane.cli

import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.usecase.AgentDetection
import dev.taxilane.domain.usecase.CleanupSelection
import dev.taxilane.engine.TaxilaneEngine

internal suspend fun TaxilaneEngine.agentsForCleanup(config: ProjectConfig, worktrees: List<Worktree>): AgentDetection =
    detectRunningAgents.detectOnce(config, worktrees.filterNot { it.isMain || it.isPrunable })

internal suspend fun TaxilaneEngine.removalRefusal(config: ProjectConfig, worktree: Worktree, warn: (String) -> Unit): String? {
    val detection = detectRunningAgents.detectOnce(config, listOf(worktree))
    val agents = detection.agents[worktree.path].orEmpty()
    if (agents.isNotEmpty()) return "${agents.map { it.name }.distinct().joinToString()} is running in ${worktree.path}; use --force to remove it anyway"
    warnWhenUnchecked(detection, warn)
    return detection.unchecked?.let {
        "couldn't check for running agents, so ${worktree.path} was kept; try again, or use --force to remove it anyway, even with uncommitted changes: ${it.detail}"
    }
}

internal fun warnWhenUnchecked(detection: AgentDetection, warn: (String) -> Unit) {
    if (!detection.scanTimedOut) canCleanUp(detection, warn)
}

internal fun canCleanUp(detection: AgentDetection, warn: (String) -> Unit): Boolean {
    val failure = detection.scanFailure ?: return true
    warn("taxilane: ${cleanupAgentWarning(detection)}: ${failure.message}")
    return !detection.scanTimedOut
}

internal fun cleanPlan(selection: CleanupSelection, skipped: List<CleanSkippedJson>, dryRun: Boolean) = CleanJson(
    dryRun = dryRun,
    candidates = selection.candidates.map { CleanCandidateJson(it.path, it.branch, it.isPrunable) },
    keptForAgents = selection.keptForRunningAgent.map { (worktree, running) -> CleanKeptJson(worktree.path, running.map { it.name }.distinct()) },
    skipped = skipped,
)

private fun cleanupAgentWarning(detection: AgentDetection): String = when {
    detection.scanTimedOut -> "couldn't check for running agents, so nothing was cleaned up; try again"
    detection.agents.isEmpty() -> "couldn't check for running agents, so none were taken into account"
    else -> "couldn't check for running agents, so only the ones Herdr, the Herdr app or Orca report were taken into account"
}

internal fun dryRunHint(command: CliCommand.Clean, worktrees: Int, simulatorOrphans: Boolean, avdOrphans: Boolean, derivedDataOrphans: Boolean): String {
    val flags = listOfNotNull(
        "--delete-branches".takeIf { command.deleteBranches },
        "--stop-gradle-daemons".takeIf { command.stopGradleDaemons },
        "--stop-maven-daemons".takeIf { command.stopMavenDaemons },
        "--stop-emulators".takeIf { command.stopEmulators },
        "--delete-simulators".takeIf { command.deleteSimulators },
        PRUNE_AVDS.takeIf { command.pruneAvds },
        "--delete-derived-data".takeIf { command.deleteDerivedData },
        "--down-compose-projects".takeIf { command.downComposeProjects },
        "--compose-volumes".takeIf { command.removeComposeVolumes },
        "--yes",
    )
    val what = listOfNotNull(
        when (worktrees) {
            0 -> null
            1 -> "the worktree"
            else -> "the worktrees"
        },
        "the orphaned simulators".takeIf { simulatorOrphans },
        "the orphaned AVDs".takeIf { avdOrphans },
        "the orphaned DerivedData".takeIf { derivedDataOrphans },
    )
    val listed = if (what.size > 1) what.dropLast(1).joinToString(", ") + " and " + what.last() else what.single()
    return "Run 'taxilane clean ${flags.joinToString(" ")}' to remove $listed."
}

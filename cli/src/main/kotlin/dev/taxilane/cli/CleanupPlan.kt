package dev.taxilane.cli

import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.usecase.AgentDetection
import dev.taxilane.domain.usecase.AgentSearch
import dev.taxilane.domain.usecase.CleanupSelection
import dev.taxilane.domain.usecase.orLast
import dev.taxilane.engine.TaxilaneEngine

internal suspend fun TaxilaneEngine.agentsForCleanup(config: ProjectConfig, worktrees: List<Worktree>): AgentDetection {
    val search = AgentSearch(config.agents.map { it.agentCommand }, worktrees.filterNot { it.isMain || it.isPrunable })
    return detectRunningAgents.detect(listOf(search), AgentDetection.NONE).orLast(AgentDetection.NONE)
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
    detection.scanTimedOut -> "couldn't check for running agents, so nothing was cleaned up; try again, or remove a worktree with 'taxilane remove'"
    detection.agents.isEmpty() -> "couldn't check for running agents, so none were taken into account"
    else -> "couldn't check for running agents, so only the ones Herdr, the Herdr app or Orca report were taken into account"
}

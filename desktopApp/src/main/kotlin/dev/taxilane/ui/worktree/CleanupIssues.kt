package dev.taxilane.ui.worktree

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.usecase.AvdDeletion
import dev.taxilane.domain.usecase.BranchDeletion
import dev.taxilane.domain.usecase.CleanupFailure
import dev.taxilane.domain.usecase.CleanupReport
import dev.taxilane.domain.usecase.KeptBranch
import dev.taxilane.domain.usecase.WorktreeRemoval
import dev.taxilane.ui.i18n.Strings
import dev.taxilane.ui.i18n.describe

private const val ORPHANED_AVDS = ""

internal fun CleanupReport.hasIssues(): Boolean =
    failures.isNotEmpty() || keptBranches.isNotEmpty() || keptAvds().isNotEmpty() || composeUnavailable != null ||
        composeDown?.failures.orEmpty().isNotEmpty() || composeResources?.failures.orEmpty().isNotEmpty()

internal fun removalIssues(path: String, removal: WorktreeRemoval): CleanupReport? =
    CleanupReport(
        removed = emptyList(),
        keptBranches = emptyList(),
        failures = emptyList(),
        avds = mapOf(path to removal.avds),
        composeDown = removal.compose?.down,
        composeUnavailable = removal.compose?.unavailable,
        composeResources = removal.compose?.resources,
    ).takeIf { it.hasIssues() }

internal fun CleanupReport.withOrphanedAvds(deletion: AvdDeletion): CleanupReport = copy(avds = avds + (ORPHANED_AVDS to deletion))

internal fun CleanupReport.keptAvds(): List<CleanupFailure> =
    avds.flatMap { (path, deletion) -> deletion.failures.map { CleanupFailure(path, it) } }

internal fun CleanupFailure.describeKeptAvds(strings: Strings): String {
    val description = strings.describe(error)
    val reason = "${description.summary} ${description.nextStep}"
    return if (path == ORPHANED_AVDS) strings.orphanedAvdsKept(reason) else strings.worktreeAvdsKept(path, reason)
}

internal fun KeptBranch.describe(strings: Strings): String =
    (outcome as? BranchDeletion.KeptFailed)?.let { strings.worktreeRemovedBranchKeptFailed(name, it.reason) } ?: strings.branchKept(name)

internal fun CleanupFailure.reason(strings: Strings): String =
    (error.cause as? CommandExecutionException)?.message ?: strings.describe(error).summary

package dev.taxilane.ui.worktree

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.usecase.BranchDeletion
import dev.taxilane.domain.usecase.CleanupFailure
import dev.taxilane.domain.usecase.CleanupReport
import dev.taxilane.domain.usecase.ComposeTeardown
import dev.taxilane.domain.usecase.KeptBranch
import dev.taxilane.ui.i18n.Strings
import dev.taxilane.ui.i18n.describe

internal fun CleanupReport.hasIssues(): Boolean =
    failures.isNotEmpty() || keptBranches.isNotEmpty() || composeUnavailable != null ||
        composeDown?.failures.orEmpty().isNotEmpty() || composeResources?.failures.orEmpty().isNotEmpty()

internal fun composeTeardownIssues(compose: ComposeTeardown): CleanupReport? =
    CleanupReport(emptyList(), emptyList(), emptyList(), composeDown = compose.down, composeUnavailable = compose.unavailable, composeResources = compose.resources)
        .takeIf { it.hasIssues() }

internal fun KeptBranch.describe(strings: Strings): String =
    (outcome as? BranchDeletion.KeptFailed)?.let { strings.worktreeRemovedBranchKeptFailed(name, it.reason) } ?: strings.branchKept(name)

internal fun CleanupFailure.reason(strings: Strings): String =
    (error.cause as? CommandExecutionException)?.message ?: strings.describe(error).summary

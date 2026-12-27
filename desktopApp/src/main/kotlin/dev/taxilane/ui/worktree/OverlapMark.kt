package dev.taxilane.ui.worktree

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.JoinInner
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.SharedWithWorktree
import dev.taxilane.ui.components.WithTooltip
import dev.taxilane.ui.i18n.Strings
import dev.taxilane.ui.theme.TaxilaneTheme

internal const val SHARED_MARK_TAG = "row-overlap-shared"
internal const val CONFLICT_MARK_TAG = "row-overlap-conflict"

data class OverlapMark(val label: String, val conflicts: Boolean)

fun overlapMark(shared: List<SharedWithWorktree>, strings: Strings): OverlapMark? {
    if (shared.isEmpty()) return null
    val merges = shared.flatMap { it.files }.groupBy({ it.path }, { it.merge }).values
    val conflicts = merges.count { MergeForecast.Conflict in it }
    val label = strings.overlapTexts.markLabel(
        files = merges.size,
        worktree = shared.singleOrNull()?.let { otherWorktreeName(it.other) },
        worktrees = shared.size,
        conflicts = conflicts,
        unknown = merges.count { forecasts -> MergeForecast.Conflict !in forecasts && forecasts.any { it is MergeForecast.Unknown } },
    )
    return OverlapMark(label, conflicts > 0)
}

@Composable
internal fun OverlapMarkIcon(mark: OverlapMark) {
    WithTooltip(label = mark.label) {
        Icon(
            imageVector = if (mark.conflicts) Icons.Default.Warning else Icons.Default.JoinInner,
            contentDescription = mark.label,
            tint = if (mark.conflicts) TaxilaneTheme.status.warning.color else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(CellIconSize).testTag(if (mark.conflicts) CONFLICT_MARK_TAG else SHARED_MARK_TAG),
        )
    }
}

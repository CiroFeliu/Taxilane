package dev.taxilane.ui.worktree

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.taxilane.ui.components.ColumnSpec
import dev.taxilane.ui.components.WithTooltip
import dev.taxilane.ui.theme.TaxilaneTheme

private val BadgeSize = 20.dp
private val BadgeIconSize = 12.dp
private val BadgeOutlineWidth = 1.dp
internal val BadgeColumn = ColumnSpec(width = BadgeSize)

@Composable
internal fun StateBadgeKind.color(): Color = TaxilaneTheme.status.of(status).color

@Composable
private fun StateBadgeKind.onColor(): Color = if (outlined) color() else TaxilaneTheme.status.of(status).onColor

internal fun StateBadgeKind.icon(): ImageVector = when (this) {
    StateBadgeKind.WAITING_FOR_YOU -> Icons.Default.PriorityHigh
    StateBadgeKind.UNFINISHED -> Icons.Default.Edit
    StateBadgeKind.AGENT_WORKING -> Icons.Default.PlayArrow
    StateBadgeKind.NEW -> Icons.Default.Add
    StateBadgeKind.STOPPED -> Icons.Default.Pause
    StateBadgeKind.MERGED -> Icons.Default.Check
    StateBadgeKind.INACTIVE -> Icons.Default.Bedtime
    StateBadgeKind.FOLDER_MISSING -> Icons.Default.FolderOff
    StateBadgeKind.OTHER -> Icons.Default.Remove
}

@Composable
internal fun StateBadgeCell(badge: StateBadge) {
    WithTooltip(label = badge.label) {
        Box(
            modifier = Modifier.size(BadgeSize).then(
                if (badge.kind.outlined) {
                    Modifier.border(BadgeOutlineWidth, badge.kind.color(), CircleShape)
                } else {
                    Modifier.background(badge.kind.color(), CircleShape)
                },
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = badge.kind.icon(),
                contentDescription = badge.label,
                tint = badge.kind.onColor(),
                modifier = Modifier.size(BadgeIconSize),
            )
        }
    }
}

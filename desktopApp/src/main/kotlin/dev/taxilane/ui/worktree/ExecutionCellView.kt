package dev.taxilane.ui.worktree

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DesktopMac
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.taxilane.ui.components.AgentIndicator
import dev.taxilane.ui.components.AgentIndicatorModel
import dev.taxilane.ui.components.WithTooltip
import dev.taxilane.ui.components.interactive
import dev.taxilane.ui.theme.TaxilaneTheme

internal const val AGENT_PHASE_TAG = "row-agent-phase"

@Composable
internal fun ExecutionCellView(cell: ExecutionCell, compact: Boolean, onFocusAgent: (() -> Unit)?) {
    val focus = cell.agent?.let { agent -> onFocusAgent?.takeIf { agent.focusable } }
    val agentIndicator: @Composable () -> Unit = {
        cell.agent?.let { agent -> AgentIndicator(agent, compact = compact, onClick = focus) }
    }
    Column {
        if (compact) {
            CellLine {
                agentIndicator()
                cell.device?.let { DeviceLineView(it, compact = true) }
            }
            CellLine { cell.agent?.let { CompactAgentPhase(it, focus) } }
        } else {
            CellLine { agentIndicator() }
            CellLine { cell.device?.let { DeviceLineView(it, compact = false) } }
        }
    }
}

@Composable
private fun CompactAgentPhase(agent: AgentIndicatorModel, onClick: (() -> Unit)?) {
    val clickable = onClick?.let { Modifier.interactive(onClick = it) } ?: Modifier
    WithTooltip(label = agent.tooltip) {
        CellLine(clickable.semantics { hideFromAccessibility() }) {
            Text(
                agent.phaseLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).testTag(AGENT_PHASE_TAG),
            )
            if (agent.moreCount > 0) {
                Text("+${agent.moreCount}", style = TaxilaneTheme.typography.dataSmall, maxLines = 1)
            }
        }
    }
}

@Composable
private fun DeviceLineView(device: DeviceLine, compact: Boolean) {
    val color = TaxilaneTheme.status.of(device.status).color
    WithTooltip(label = device.tooltip) {
        CellLine {
            Icon(
                imageVector = device.kind.icon,
                contentDescription = device.label,
                tint = color,
                modifier = Modifier.size(CellIconSize),
            )
            if (!compact) {
                Text(
                    device.label,
                    style = TaxilaneTheme.typography.dataSmall,
                    color = color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (device.moreCount > 0) {
                    Text("+${device.moreCount}", style = TaxilaneTheme.typography.dataSmall, maxLines = 1)
                }
            }
        }
    }
}

private val SecondLineKind.icon: ImageVector
    get() = when (this) {
        SecondLineKind.DESKTOP_HOLDER, SecondLineKind.DESKTOP_WAITING -> Icons.Default.DesktopMac
        SecondLineKind.EMULATOR -> Icons.Default.PhoneAndroid
        SecondLineKind.SIMULATOR -> Icons.Default.PhoneIphone
        SecondLineKind.HEADLESS_APP -> Icons.Default.DesktopWindows
    }

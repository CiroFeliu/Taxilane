package dev.taxilane.ui.worktree

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.taxilane.domain.model.Worktree
import dev.taxilane.ui.components.ActionSlot
import dev.taxilane.ui.components.AgentIndicator
import dev.taxilane.ui.components.ColumnSpec
import dev.taxilane.ui.components.DataCell
import dev.taxilane.ui.components.DataRow
import dev.taxilane.ui.components.RowLines
import dev.taxilane.ui.components.interactive
import dev.taxilane.ui.i18n.LocalStrings
import java.time.Instant

internal const val SESSION_LINE_TAG = "agent-session-line"
internal const val SESSIONS_TOGGLE_TAG = "agent-sessions-toggle"

class SessionsToggle(val expanded: Boolean, val focus: SessionKeyboardFocus, val onToggle: () -> Unit)

class SessionKeyboardFocus {
    private var holder by mutableStateOf<Any?>(null)

    val isHeld: Boolean get() = holder != null

    fun release() {
        holder = null
    }

    fun update(key: Any, focused: Boolean) {
        if (focused) holder = key else if (holder == key) holder = null
    }
}

class SessionLineColumns(val alias: Dp?, val stateLabel: Dp?)

internal fun sessionsToggle(board: WorktreeBoard, holder: ProjectWorktrees, worktree: Worktree, focus: SessionKeyboardFocus): SessionsToggle? {
    if (holder.agents.orEmpty()[worktree.path].orEmpty().size < 2) return null
    return SessionsToggle(worktree.path in board.expandedSessions, focus) { board.toggleSessions(worktree.path) }
}

@Composable
internal fun SessionsChevron(toggle: SessionsToggle) {
    val strings = LocalStrings.current
    Icon(
        imageVector = if (toggle.expanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
        contentDescription = if (toggle.expanded) strings.hideSessions else strings.showSessions,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .testTag(SESSIONS_TOGGLE_TAG)
            .holding(toggle.focus)
            .interactive(shape = MaterialTheme.shapes.extraSmall, onClick = toggle.onToggle)
            .size(ToggleSize),
    )
}

@Composable
private fun Modifier.holding(focus: SessionKeyboardFocus): Modifier {
    val key = remember { Any() }
    DisposableEffect(focus) { onDispose { focus.update(key, focused = false) } }
    return onFocusChanged { focus.update(key, it.hasFocus) }
}

@Composable
internal fun AgentSessionLineFor(board: WorktreeBoard, line: ListItem.SessionLine, compact: Boolean, columns: SessionLineColumns, focus: SessionKeyboardFocus) {
    val holder = line.entry.holder
    val model = agentSessionLine(line.agent, holder.agentsReadAt, Instant.now(), LocalStrings.current) ?: return
    AgentSessionLine(model, compact, columns, Modifier.holding(focus)) {
        board.select(line.entry.ref)
        sessionFocusTarget(line.agent)?.let { holder.focus(line.entry.worktree, it) }
    }
}

@Composable
internal fun AgentSessionLine(model: AgentSessionLineModel, compact: Boolean, columns: SessionLineColumns, modifier: Modifier = Modifier, onClick: () -> Unit) {
    DataRow(
        cells = listOfNotNull(
            columns.alias?.let { DataCell(ColumnSpec(width = it)) {} },
            DataCell(BadgeColumn) {},
            columns.stateLabel?.let { DataCell(stateLabelColumn(it)) {} },
            DataCell(ExecutionColumn) { narrow -> SessionState(model, narrow) },
            DataCell(NameColumn, Modifier.padding(start = NameIndent)) { SessionName(model.name) },
            DataCell(GitColumn) {},
            DataCell(TimeColumn) { model.time?.let { time -> SessionTime(time) } },
        ),
        modifier = modifier.testTag(SESSION_LINE_TAG),
        lines = RowLines.ONE,
        compact = compact,
        onSelect = onClick,
        actions = ActionSlot(width = RowActionSlotSize) {},
    )
}

@Composable
private fun SessionState(model: AgentSessionLineModel, compact: Boolean) {
    AgentIndicator(if (compact) model.indicator.copy(label = model.indicator.phaseLabel) else model.indicator)
}

@Composable
internal fun SessionName(name: String, modifier: Modifier = Modifier) {
    Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

@Composable
private fun SessionTime(time: String) {
    Text(time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
}

private val ToggleSize = 16.dp
private val NameIndent = 20.dp

package dev.taxilane.ui.worktree

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.taxilane.ui.components.ColumnSpec
import dev.taxilane.ui.components.CompactBehavior
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.Strings

internal val CompactListWidth = 760.dp
private val StateLabelSlack = 2.dp
internal const val STATE_LABEL_TAG = "row-state-label"

internal fun fitStateLabelColumnWidth(longest: Dp): Dp = longest + StateLabelSlack

internal fun fitsStateLabel(listWidth: Dp, labelWidth: Dp): Boolean = listWidth >= CompactListWidth + labelWidth + Spacing.sm

internal fun stateLabelColumn(width: Dp): ColumnSpec = ColumnSpec(width = width, compact = CompactBehavior.Hide)

@Composable
internal fun listAliasWidth(items: List<ListItem>, board: WorktreeBoard): Dp = aliasColumnWidth(
    items.mapNotNull { item ->
        when (item) {
            is ListItem.ChangeRow -> item.aliased.alias
            is ListItem.ChangeChild -> item.aliased.alias
            is ListItem.StateRow -> board.aliasOf(item.entry.project.id)
            else -> null
        }
    },
)

@Composable
internal fun listStateLabelWidth(groupedByState: Boolean, listWidth: Dp): Dp? {
    if (groupedByState) return null
    val width = stateLabelColumnWidth(LocalStrings.current)
    return width.takeIf { fitsStateLabel(listWidth, it) }
}

@Composable
internal fun stateLabelColumnWidth(strings: Strings): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodySmall
    val density = LocalDensity.current
    val longest = remember(strings, style, density) {
        StateBadgeKind.entries.maxOf { measurer.measure(it.rowLabel(strings), style, maxLines = 1).size.width }
    }
    return fitStateLabelColumnWidth(with(density) { longest.toDp() })
}

@Composable
internal fun StateLabelCell(badge: StateBadge) {
    Column(Modifier.testTag(STATE_LABEL_TAG)) {
        CellLine {
            Text(
                badge.rowLabel,
                style = MaterialTheme.typography.bodySmall,
                color = badge.kind.color(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

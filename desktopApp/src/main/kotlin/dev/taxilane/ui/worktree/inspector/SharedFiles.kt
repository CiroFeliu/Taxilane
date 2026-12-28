package dev.taxilane.ui.worktree.inspector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.SharedFile
import dev.taxilane.domain.model.SharedWithWorktree
import dev.taxilane.domain.model.Worktree
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.Strings
import dev.taxilane.ui.i18n.describe
import dev.taxilane.ui.theme.TaxilaneTheme
import dev.taxilane.ui.worktree.OverlapState
import dev.taxilane.ui.worktree.otherWorktreeName

const val MAX_SHARED_FILES = 10
private val ConflictIconSize = 14.dp

fun sharedFileCount(shared: List<SharedWithWorktree>): Int = shared.flatMap { it.files }.distinctBy { it.path }.size

fun overlapNotice(state: OverlapState, worktree: Worktree, strings: Strings): String? = when {
    worktree.isPrunable -> null
    state is OverlapState.Failed -> strings.overlapTexts.unreadable(strings.describe(state.error).summary)
    state is OverlapState.Read -> state.skipped.firstOrNull { it.path == worktree.path }?.let { strings.overlapTexts.notCompared(it.reason, it.detail) }
    else -> null
}

@Composable
fun SharedFiles(shared: List<SharedWithWorktree>, notice: String?) {
    if (notice != null) SecondaryLine(notice)
    shared.forEach { SharedFilesOf(it) }
}

@Composable
private fun SharedFilesOf(shared: SharedWithWorktree) {
    val strings = LocalStrings.current
    Column(Modifier.padding(top = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        SecondaryLine(strings.overlapTexts.alsoChangedIn(otherWorktreeName(shared.other)))
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                shared.files.take(MAX_SHARED_FILES).forEach { SharedFileLine(it) }
            }
        }
        val hidden = shared.files.size - MAX_SHARED_FILES
        if (hidden > 0) SecondaryLine(strings.overlapTexts.moreFiles(hidden))
    }
}

@Composable
private fun SharedFileLine(file: SharedFile) {
    val strings = LocalStrings.current
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (file.conflicts) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = TaxilaneTheme.status.warning.color,
                    modifier = Modifier.size(ConflictIconSize),
                )
            }
            Text(file.path, style = TaxilaneTheme.typography.dataSmall)
        }
        when (val merge = file.merge) {
            MergeForecast.Clean -> Unit
            MergeForecast.Conflict -> Text(
                strings.overlapTexts.wouldConflict,
                style = MaterialTheme.typography.bodySmall,
                color = TaxilaneTheme.status.warning.color,
            )
            is MergeForecast.Unknown -> SecondaryLine(strings.overlapTexts.cantTell(merge))
        }
    }
}

@Composable
private fun SecondaryLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

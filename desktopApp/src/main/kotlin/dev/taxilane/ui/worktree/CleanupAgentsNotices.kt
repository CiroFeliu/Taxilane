package dev.taxilane.ui.worktree

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.taxilane.ui.components.Notice
import dev.taxilane.ui.components.NoticeKind
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.i18n.LocalStrings

@Composable
fun CleanupAgentsNotices(cleanupAgents: CleanupAgents) {
    val strings = LocalStrings.current
    cleanupAgents.keptGroup?.let { group ->
        Notice(
            kind = NoticeKind.WARNING,
            message = group.describe(strings),
            onDismiss = { cleanupAgents.dismissKeptGroup() },
            modifier = Modifier.padding(top = Spacing.sm),
        )
    }
    if (cleanupAgents.isUncheckedNoticeShown) AgentsUncheckedNotice(onDismiss = { cleanupAgents.dismissUncheckedNotice() })
}

@Composable
fun AgentsUncheckedNotice(onDismiss: () -> Unit) {
    Notice(
        kind = NoticeKind.WARNING,
        message = LocalStrings.current.cleanupAgentsUnchecked,
        onDismiss = onDismiss,
        modifier = Modifier.padding(top = Spacing.sm),
    )
}

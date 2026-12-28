package dev.taxilane.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.taxilane.domain.usecase.UninstallPreview
import dev.taxilane.ui.components.DangerButton
import dev.taxilane.ui.components.DangerTextButton
import dev.taxilane.ui.components.ErrorNotice
import dev.taxilane.ui.components.NeutralTextButton
import dev.taxilane.ui.components.Notice
import dev.taxilane.ui.components.NoticeKind
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.components.TaxilaneDialog
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.describe
import kotlinx.coroutines.launch

internal const val UninstallButtonTag = "uninstall-taxilane"

@Composable
fun UninstallSection(state: UninstallState) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    DangerTextButton(onClick = { scope.launch { state.request() } }, modifier = Modifier.testTag(UninstallButtonTag)) {
        Text(strings.uninstallTaxilane)
    }
    state.previewError?.let { ErrorNotice(error = it, onDismiss = state::dismissPreviewError) }
    if (state.failures.isNotEmpty()) {
        Notice(
            kind = NoticeKind.ERROR,
            message = strings.uninstallFailedTitle,
            onDismiss = state::dismissFailures,
            details = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    state.failures.forEach { Text(strings.uninstallFailure(it), style = MaterialTheme.typography.bodySmall) }
                }
            },
        )
    }
    state.pending?.let { UninstallDialog(it, state, onConfirm = { scope.launch { state.confirm() } }) }
}

@Composable
private fun UninstallDialog(preview: UninstallPreview, state: UninstallState, onConfirm: () -> Unit) {
    val strings = LocalStrings.current
    TaxilaneDialog(
        title = strings.uninstallDialogTitle,
        onDismissRequest = state::cancel,
        confirm = { DangerButton(onClick = onConfirm, enabled = !state.working) { Text(strings.uninstallConfirm) } },
        dismiss = { NeutralTextButton(onClick = state::cancel, enabled = !state.working) { Text(strings.claudeHooksCancel) } },
        dismissible = !state.working,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(strings.uninstallDialogIntro, style = MaterialTheme.typography.bodyMedium)
            if (preview.isEmpty) Text(strings.uninstallNothingLeft, style = MaterialTheme.typography.bodySmall)
            preview.items.forEach { item ->
                Text(strings.uninstallItem(item.kind, item.path), style = MaterialTheme.typography.bodySmall)
                item.problem?.let { Text(strings.describe(it).summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
            preview.herdrRemoval?.let { Text(strings.uninstallHerdrNote(it.joinToString(" ")), style = MaterialTheme.typography.bodySmall) }
        }
    }
}

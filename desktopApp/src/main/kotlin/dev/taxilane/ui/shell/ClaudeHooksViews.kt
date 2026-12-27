package dev.taxilane.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.CommandLineToolState
import dev.taxilane.ui.components.TaxilaneDialog
import dev.taxilane.ui.components.ErrorNotice
import dev.taxilane.ui.components.NeutralTextButton
import dev.taxilane.ui.components.Notice
import dev.taxilane.ui.components.NoticeKind
import dev.taxilane.ui.components.PrimaryButton
import dev.taxilane.ui.components.SecondaryButton
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.Strings
import kotlinx.coroutines.launch

@Composable
fun ClaudeHooksSection(state: ClaudeHooksState, os: HostOs = HostOs.current(), herdrPlugin: HerdrPluginSettings? = null) {
    val strings = LocalStrings.current
    Text(
        strings.claudeCodeLabel,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = Spacing.md),
    )
    state.status?.let { Text(strings.claudeHooksStatus(it.state), style = MaterialTheme.typography.bodyMedium) }
    state.error?.let { ErrorNotice(error = it, onDismiss = state::dismissError) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        state.installAction?.let { action -> HooksActionButton(state, action, strings, prominent = true) }
        if (state.canRemove) {
            NeutralTextButton(onClick = { state.request(HooksAction.REMOVE) }) { Text(strings.claudeHooksRemove) }
        }
    }
    if (state.installAction != null && state.toolNeedsAttention) {
        Text(strings.claudeHooksNeedsTool, style = MaterialTheme.typography.bodySmall)
    }
    CommandLineToolPrerequisite(state, os, showWhenReady = true)
    state.pending?.let { ClaudeHooksConfirmDialog(it, state, strings) }
    herdrPlugin?.let { HerdrPluginPart(it) }
}

@Composable
private fun HooksActionButton(state: ClaudeHooksState, action: HooksAction, strings: Strings, prominent: Boolean) {
    val label = if (action == HooksAction.UPDATE) strings.claudeHooksUpdate else strings.claudeHooksInstall
    if (prominent) {
        PrimaryButton(onClick = { state.request(action) }, enabled = state.canChangeHooks) { Text(label) }
    } else {
        SecondaryButton(onClick = { state.request(action) }, enabled = state.canChangeHooks) { Text(label) }
    }
}

@Composable
internal fun CommandLineToolPrerequisite(state: ClaudeHooksState, os: HostOs, showWhenReady: Boolean) {
    val status = state.toolStatus
    if (status == null) {
        if (showWhenReady) CommandLineToolUnread(state)
        return
    }
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val needsAttention = state.toolNeedsAttention
    if (!needsAttention && !showWhenReady) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.padding(top = if (showWhenReady) Spacing.sm else 0.dp)) {
        if (showWhenReady) Text(strings.commandLineToolLabel, style = MaterialTheme.typography.labelLarge)
        Text(strings.commandLineToolStatus(status), style = MaterialTheme.typography.bodyMedium)
        if (showWhenReady) CommandLineToolReadError(state)
        if (needsAttention && showWhenReady) {
            Text(strings.commandLineToolNeededByHooks, style = MaterialTheme.typography.bodySmall)
        }
        if (status.state == CommandLineToolState.INSTALLED_NOT_ON_PATH && !status.restartNeeded) {
            Text(strings.commandLineToolPathHint(status, os), style = MaterialTheme.typography.bodySmall)
        }
        if (needsAttention && !status.canInstall) {
            Text(strings.commandLineToolManualSteps(os), style = MaterialTheme.typography.bodySmall)
        }
        state.toolInstallation?.let { Text(strings.commandLineToolInstalled(it), style = MaterialTheme.typography.bodySmall) }
        state.toolError?.let {
            ErrorNotice(error = it, onDismiss = state::dismissToolError)
            if (!status.canInstall || needsAttention) Text(strings.commandLineToolManualSteps(os), style = MaterialTheme.typography.bodySmall)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (state.offersToolInstallation) {
                val label = if (state.toolNeedsRepair) strings.commandLineToolRepair else strings.commandLineToolInstall
                PrimaryButton(onClick = { scope.launch { state.installTool() } }) { Text(label) }
            }
            if (status.installedByApp) {
                NeutralTextButton(onClick = { scope.launch { state.removeTool() } }) { Text(strings.commandLineToolRemove) }
            }
        }
    }
}

@Composable
private fun CommandLineToolUnread(state: ClaudeHooksState) {
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.padding(top = Spacing.sm)) {
        Text(strings.commandLineToolLabel, style = MaterialTheme.typography.labelLarge)
        if (state.toolReadError == null) Text(strings.commandLineToolChecking, style = MaterialTheme.typography.bodyMedium)
        CommandLineToolReadError(state)
    }
}

@Composable
private fun CommandLineToolReadError(state: ClaudeHooksState) {
    val scope = rememberCoroutineScope()
    state.toolReadError?.let { ErrorNotice(error = it, onDismiss = null, onRetry = { scope.launch { state.refreshTool() } }) }
}

@Composable
private fun ClaudeHooksConfirmDialog(change: PendingHooksChange, state: ClaudeHooksState, strings: Strings) {
    TaxilaneDialog(
        title = strings.claudeHooksDialogTitle(change.action),
        onDismissRequest = state::cancel,
        confirm = { PrimaryButton(onClick = state::confirm) { Text(strings.claudeHooksConfirm) } },
        dismiss = { NeutralTextButton(onClick = state::cancel) { Text(strings.claudeHooksCancel) } },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(strings.claudeHooksChangesIn(change.path, change.preview.linkTarget), style = MaterialTheme.typography.bodyMedium)
            change.preview.added.forEach { Text(strings.claudeHooksAdded(it), style = MaterialTheme.typography.bodySmall) }
            change.preview.replaced.forEach { Text(strings.claudeHooksReplaced(it), style = MaterialTheme.typography.bodySmall) }
            change.preview.removed.forEach { Text(strings.claudeHooksRemoved(it), style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
fun ClaudeHooksNotice(
    state: ClaudeHooksState,
    claudeWithoutState: Boolean,
    modifier: Modifier = Modifier,
    os: HostOs = HostOs.current(),
) {
    when {
        state.suggestsRepairing -> HooksRepairNotice(state, os, modifier)
        claudeWithoutState && state.suggestsInstalling -> HooksInstallNotice(state, os, modifier)
    }
}

@Composable
private fun HooksRepairNotice(state: ClaudeHooksState, os: HostOs, modifier: Modifier) {
    Notice(
        kind = NoticeKind.WARNING,
        message = LocalStrings.current.claudeHooksRepairMessage,
        onDismiss = state.repairNotice::dismiss,
        modifier = modifier,
        details = { HooksNoticeDetails(state, os, state.repairNotice) },
    )
}

@Composable
private fun HooksInstallNotice(state: ClaudeHooksState, os: HostOs, modifier: Modifier) {
    val strings = LocalStrings.current
    Notice(
        kind = NoticeKind.INFO,
        message = if (state.canChangeHooks) strings.claudeHooksNoticeMessage else strings.claudeHooksNoticeToolMessage,
        onDismiss = state.installNotice::dismiss,
        modifier = modifier,
        details = {
            HooksNoticeDetails(state, os, state.installNotice) {
                state.installAction?.let { HooksActionButton(state, it, strings, prominent = true) }
            }
        },
    )
    state.pending?.let { ClaudeHooksConfirmDialog(it, state, strings) }
}

@Composable
private fun HooksNoticeDetails(state: ClaudeHooksState, os: HostOs, dismissal: NoticeDismissal, action: @Composable () -> Unit = {}) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        CommandLineToolPrerequisite(state, os, showWhenReady = false)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            action()
            NeutralTextButton(onClick = dismissal::dismiss) { Text(LocalStrings.current.claudeHooksNoticeDismiss) }
        }
    }
}

package dev.taxilane.ui.projectconfig

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.taxilane.domain.model.printableLines
import dev.taxilane.ui.components.DialogSize
import dev.taxilane.ui.components.NeutralTextButton
import dev.taxilane.ui.components.PrimaryButton
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.components.TaxilaneDialog
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.theme.TaxilaneTheme

private val PreviewMaxHeight = 280.dp

@Composable
internal fun RepositoryPreviewDialog(content: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    TaxilaneDialog(
        title = strings.repositoryPreviewTitle,
        onDismissRequest = onDismiss,
        size = DialogSize.Medium,
        confirm = { PrimaryButton(onClick = onConfirm) { Text(strings.repositoryPreviewConfirm) } },
        dismiss = { NeutralTextButton(onClick = onDismiss) { Text(strings.cancel) } },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(strings.repositoryPreviewMessage)
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().heightIn(max = PreviewMaxHeight)) {
                Text(
                    printableLines(content),
                    style = TaxilaneTheme.typography.data,
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(Spacing.sm),
                )
            }
        }
    }
}

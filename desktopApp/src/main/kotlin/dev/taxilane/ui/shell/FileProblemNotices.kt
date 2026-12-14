package dev.taxilane.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.taxilane.ui.components.ErrorNotice
import dev.taxilane.ui.components.Spacing

@Composable
fun FileProblemNotices(viewModel: ShellViewModel, modifier: Modifier = Modifier) {
    if (viewModel.fileProblems.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        viewModel.fileProblems.forEach { problem ->
            ErrorNotice(error = problem, onDismiss = viewModel::dismissFileProblems)
        }
    }
}

package dev.taxilane.ui.shell

import dev.taxilane.ui.actions.ActionId
import dev.taxilane.ui.actions.ActionSpec
import dev.taxilane.ui.i18n.Strings

data class WorktreeActions(
    val onFind: () -> Unit,
    val menuBar: (Strings) -> List<ActionSpec>,
    val onRun: (ActionId) -> Unit,
    val onClearSelection: () -> Unit,
    val onEscape: () -> Unit,
    val hasSelection: () -> Boolean,
)

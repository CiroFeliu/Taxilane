package dev.taxilane.ui.shell

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import dev.taxilane.ui.actions.ActionId
import dev.taxilane.ui.actions.ActionShortcut
import dev.taxilane.ui.actions.ActionSpec
import dev.taxilane.ui.i18n.Strings
import dev.taxilane.ui.isMacOs

data class AppMenu(val title: String, val entries: List<AppMenuEntry>)

sealed interface AppMenuEntry {
    data class Item(val label: String, val onClick: () -> Unit, val shortcut: KeyShortcut? = null, val enabled: Boolean = true) : AppMenuEntry

    data object Separator : AppMenuEntry
}

data class AppMenuCommands(
    val onAddProject: () -> Unit,
    val onSave: (() -> Unit)?,
    val onNewWorktree: (() -> Unit)?,
    val onFind: (() -> Unit)?,
    val onShowActive: (() -> Unit)?,
    val onShowAll: (() -> Unit)?,
    val onReload: () -> Unit,
    val onCommandPalette: () -> Unit,
    val onToggleSidebar: () -> Unit,
    val onPreferences: () -> Unit,
    val onCheckForUpdates: () -> Unit,
    val onTour: () -> Unit,
    val onCheckInstallation: () -> Unit,
    val onCopyDiagnosticReport: () -> Unit,
    val onAbout: () -> Unit,
    val onQuit: () -> Unit,
)

data class WorktreeMenu(
    val actions: List<ActionSpec>,
    val onAction: (ActionId) -> Unit,
    val onClearSelection: (() -> Unit)?,
    val hasSelection: Boolean,
    val isEditingText: Boolean,
)

fun appMenus(strings: Strings, commands: AppMenuCommands, worktree: WorktreeMenu?, mac: Boolean = isMacOs): List<AppMenu> =
    listOfNotNull(
        fileMenu(strings, commands, mac),
        worktree?.let { worktreeMenu(strings, it, mac) },
        viewMenu(strings, commands, mac),
        helpMenu(strings, commands, mac),
    )

private fun fileMenu(strings: Strings, commands: AppMenuCommands, mac: Boolean) = AppMenu(
    strings.menuFile,
    buildList {
        commands.onNewWorktree?.let { add(AppMenuEntry.Item(strings.newWorktree, it, menuShortcut(Key.N, false, mac))) }
        commands.onSave?.let { add(AppMenuEntry.Item(strings.menuSave, it, menuShortcut(Key.S, false, mac))) }
        add(AppMenuEntry.Item(strings.addProject, commands.onAddProject, menuShortcut(Key.N, true, mac)))
        if (!mac) {
            add(AppMenuEntry.Separator)
            add(AppMenuEntry.Item(strings.menuPreferences, commands.onPreferences, menuShortcut(Key.Comma, false, mac)))
            add(AppMenuEntry.Separator)
            add(AppMenuEntry.Item(strings.menuQuit, commands.onQuit, menuShortcut(Key.Q, false, mac)))
        }
    },
)

private fun worktreeMenu(strings: Strings, menu: WorktreeMenu, mac: Boolean): AppMenu {
    val actsOnSelection = menu.hasSelection && !menu.isEditingText
    return AppMenu(
        strings.menuWorktree,
        buildList {
            menu.actions.forEach { spec ->
                if (spec.isDestructive) add(AppMenuEntry.Separator)
                add(AppMenuEntry.Item(spec.label, { menu.onAction(spec.id) }, spec.shortcut?.let { keyShortcut(it, mac) }, actsOnSelection && spec.isAvailable))
            }
            menu.onClearSelection?.let { add(AppMenuEntry.Item(strings.clearSelection, it, enabled = menu.hasSelection)) }
        },
    )
}

private fun viewMenu(strings: Strings, commands: AppMenuCommands, mac: Boolean) = AppMenu(
    strings.menuView,
    buildList {
        commands.onShowActive?.let { add(AppMenuEntry.Item(strings.menuActive, it, menuShortcut(Key.One, false, mac))) }
        commands.onShowAll?.let { add(AppMenuEntry.Item(strings.menuAllWorktrees, it, menuShortcut(Key.Two, false, mac))) }
        commands.onFind?.let { add(AppMenuEntry.Item(strings.menuFind, it, menuShortcut(Key.F, false, mac))) }
        add(AppMenuEntry.Item(strings.menuCommandPalette, commands.onCommandPalette, menuShortcut(Key.K, false, mac)))
        add(AppMenuEntry.Item(strings.reload, commands.onReload, menuShortcut(Key.R, false, mac)))
        add(AppMenuEntry.Item(strings.menuToggleSidebar, commands.onToggleSidebar, menuShortcut(Key.Backslash, false, mac)))
    },
)

private fun helpMenu(strings: Strings, commands: AppMenuCommands, mac: Boolean) = AppMenu(
    strings.menuHelp,
    buildList {
        add(AppMenuEntry.Item(strings.tourMenuItem, commands.onTour))
        add(AppMenuEntry.Item(strings.menuCheckForUpdates, commands.onCheckForUpdates))
        add(AppMenuEntry.Item(strings.menuCheckInstallation, commands.onCheckInstallation))
        add(AppMenuEntry.Item(strings.menuCopyDiagnosticReport, commands.onCopyDiagnosticReport))
        if (!mac) add(AppMenuEntry.Item(strings.menuAbout, commands.onAbout))
    },
)

fun keyShortcut(shortcut: ActionShortcut, mac: Boolean): KeyShortcut? =
    menuKeys[shortcut.key]?.let { menuShortcut(it, shortcut.shift, mac) }

private val menuKeys = mapOf("O" to Key.O, "C" to Key.C, "⌫" to Key.Backspace, "N" to Key.N, "R" to Key.R)

private fun menuShortcut(key: Key, shift: Boolean, mac: Boolean) =
    KeyShortcut(key, ctrl = !mac, meta = mac, shift = shift)

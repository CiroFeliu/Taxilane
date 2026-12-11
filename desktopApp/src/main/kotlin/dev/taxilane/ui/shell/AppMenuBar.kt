package dev.taxilane.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.MenuScope

@Composable
fun FrameWindowScope.AppMenuBar(menus: List<AppMenu>) {
    MenuBar {
        menus.forEach { menu -> key(menu.title) { Menu(menu.title) { menu.entries.forEach { AppMenuEntryItem(it) } } } }
    }
}

@Composable
private fun MenuScope.AppMenuEntryItem(entry: AppMenuEntry) {
    when (entry) {
        AppMenuEntry.Separator -> Separator()
        is AppMenuEntry.Item -> Item(entry.label, enabled = entry.enabled, shortcut = entry.shortcut, onClick = entry.onClick)
    }
}

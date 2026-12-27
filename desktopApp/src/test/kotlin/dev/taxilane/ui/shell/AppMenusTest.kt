package dev.taxilane.ui.shell

import dev.taxilane.ui.isMacOs
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import dev.taxilane.ui.actions.ActionGroup
import dev.taxilane.ui.actions.ActionIcon
import dev.taxilane.ui.actions.ActionId
import dev.taxilane.ui.actions.ActionScope
import dev.taxilane.ui.actions.ActionShortcut
import dev.taxilane.ui.actions.ActionSpec
import dev.taxilane.ui.actions.Availability
import dev.taxilane.ui.actions.OpenTarget
import dev.taxilane.ui.i18n.EnglishStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppMenusTest {

    private val strings = EnglishStrings
    private val calls = mutableListOf<String>()

    private val open = ActionSpec(
        ActionId.Open(OpenTarget.FOLDER), ActionScope.WORKTREE, ActionGroup.OPEN, "Open folder", ActionIcon.FOLDER,
        shortcut = ActionShortcut("O"),
    )
    private val unmapped = ActionSpec(
        ActionId.CopyPath, ActionScope.WORKTREE, ActionGroup.COPY, "Copy path", ActionIcon.PATH,
        shortcut = ActionShortcut("P"),
    )
    private val remove = ActionSpec(
        ActionId.RemoveWorktree, ActionScope.WORKTREE, ActionGroup.DESTRUCTIVE, "Remove worktree", ActionIcon.DELETE,
        availability = Availability.Disabled("Busy"), shortcut = ActionShortcut("⌫"),
    )

    private fun record(name: String): () -> Unit = { calls += name }

    private fun commands(everything: Boolean) = AppMenuCommands(
        onAddProject = record("add project"),
        onSave = record("save").takeIf { everything },
        onNewWorktree = record("new worktree").takeIf { everything },
        onFind = record("find").takeIf { everything },
        onShowActive = record("active").takeIf { everything },
        onShowAll = record("all").takeIf { everything },
        onReload = record("reload"),
        onCommandPalette = record("palette"),
        onToggleSidebar = record("sidebar"),
        onPreferences = record("preferences"),
        onCheckForUpdates = record("updates"),
        onTour = record("tour"),
        onCheckInstallation = record("installation"),
        onCopyDiagnosticReport = record("diagnostics"),
        onAbout = record("about"),
        onQuit = record("quit"),
    )

    private fun worktree(
        actions: List<ActionSpec> = listOf(open, unmapped, remove),
        hasSelection: Boolean = true,
        isEditingText: Boolean = false,
        clearsSelection: Boolean = true,
    ) = WorktreeMenu(actions, { calls += "run $it" }, record("clear selection").takeIf { clearsSelection }, hasSelection, isEditingText)

    private fun AppMenu.labels(): List<String> = entries.map { (it as? AppMenuEntry.Item)?.label ?: "—" }

    private fun List<AppMenu>.items(): List<AppMenuEntry.Item> = flatMap { it.entries }.filterIsInstance<AppMenuEntry.Item>()

    private fun List<AppMenu>.item(label: String): AppMenuEntry.Item = items().single { it.label == label }

    @Test
    fun `elsewhere than macOS every menu is shown and every item reaches the app`() {
        val menus = appMenus(strings, commands(everything = true), worktree(), mac = false)

        assertEquals(listOf(strings.menuFile, strings.menuWorktree, strings.menuView, strings.menuHelp), menus.map { it.title })
        assertEquals(listOf(strings.newWorktree, strings.menuSave, strings.addProject, "—", strings.menuPreferences, "—", strings.menuQuit), menus[0].labels())
        assertEquals(listOf("Open folder", "Copy path", "—", "Remove worktree", strings.clearSelection), menus[1].labels())
        assertEquals(
            listOf(strings.menuActive, strings.menuAllWorktrees, strings.menuFind, strings.menuCommandPalette, strings.reload, strings.menuToggleSidebar),
            menus[2].labels(),
        )
        assertEquals(listOf(strings.tourMenuItem, strings.menuCheckForUpdates, strings.menuCheckInstallation, strings.menuCopyDiagnosticReport, strings.menuAbout), menus[3].labels())

        menus.items().forEach { it.onClick() }

        assertEquals(
            listOf(
                "new worktree", "save", "add project", "preferences", "quit", "run ${open.id}", "run ${unmapped.id}", "run ${remove.id}", "clear selection",
                "active", "all", "find", "palette", "reload", "sidebar", "tour", "updates", "installation", "diagnostics", "about",
            ),
            calls,
        )
        assertEquals(KeyShortcut(Key.N, ctrl = true), menus.item(strings.newWorktree).shortcut)
        assertEquals(KeyShortcut(Key.Comma, ctrl = true), menus.item(strings.menuPreferences).shortcut)
        assertEquals(KeyShortcut(Key.O, ctrl = true), menus.item("Open folder").shortcut)
        assertNull(menus.item("Copy path").shortcut)
        assertTrue(menus.item("Open folder").enabled)
        assertFalse(menus.item("Remove worktree").enabled)
    }

    @Test
    fun `on macOS the app menu holds settings, quit and about, and shortcuts use the command key`() {
        val menus = appMenus(strings, commands(everything = false), worktree = null, mac = true)

        assertEquals(listOf(strings.menuFile, strings.menuView, strings.menuHelp), menus.map { it.title })
        assertEquals(listOf(strings.addProject), menus[0].labels())
        assertEquals(listOf(strings.menuCommandPalette, strings.reload, strings.menuToggleSidebar), menus[1].labels())
        assertEquals(listOf(strings.tourMenuItem, strings.menuCheckForUpdates, strings.menuCheckInstallation, strings.menuCopyDiagnosticReport), menus[2].labels())
        assertEquals(KeyShortcut(Key.N, meta = true, shift = true), menus.item(strings.addProject).shortcut)
    }

    @Test
    fun `the worktree actions are disabled while typing or without a selection`() {
        val typing = appMenus(strings, commands(everything = true), worktree(isEditingText = true), mac = true)
        val unselected = appMenus(strings, commands(everything = true), worktree(hasSelection = false), mac = true)

        assertFalse(typing.item("Open folder").enabled)
        assertTrue(typing.item(strings.clearSelection).enabled)
        assertEquals(KeyShortcut(Key.O, meta = true), typing.item("Open folder").shortcut)
        assertFalse(unselected.item("Open folder").enabled)
        assertFalse(unselected.item(strings.clearSelection).enabled)
    }

    @Test
    fun `a worktree action without a shortcut has none, and the menu can go without clearing the selection`() {
        val copy = ActionSpec(ActionId.CopyLaunchCommand, ActionScope.WORKTREE, ActionGroup.COPY, "Copy launch command", ActionIcon.COPY)

        val menus = appMenus(strings, commands(everything = true), worktree(actions = listOf(copy), clearsSelection = false), mac = false)

        assertEquals(listOf("Copy launch command"), menus[1].labels())
        assertNull(menus.item("Copy launch command").shortcut)
    }

    @Test
    fun `the worktree menu's shortcuts follow the system's modifier key`() {
        assertEquals(KeyShortcut(Key.Backspace, meta = true), keyShortcut(ActionShortcut("⌫"), mac = true))
        assertEquals(KeyShortcut(Key.C, ctrl = true, shift = true), keyShortcut(ActionShortcut("C", shift = true), mac = false))
        assertNull(keyShortcut(ActionShortcut("P"), mac = false))
    }

    @Test
    fun `the menus are the running system's by default`() {
        val titles = appMenus(strings, commands(everything = true), worktree()).map { it.title }

        assertEquals(appMenus(strings, commands(everything = true), worktree(), mac = isMacOs).map { it.title }, titles)
    }
}

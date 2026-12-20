package dev.taxilane.ui.components

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TaxilaneMenuUiTest {

    private val ran = mutableListOf<String>()

    private fun entries() = listOf(
        MenuEntry.Item("Open in Herdr", { ran += "herdr" }, shortcut = "⌘O", mark = "default"),
        MenuEntry.Submenu(
            "Open in Orca",
            listOf(
                MenuEntry.Item("Claude", { ran += "orca:Claude" }, checked = true),
                MenuEntry.Item("Codex", { ran += "orca:Codex" }),
            ),
            onClick = { ran += "orca" },
        ),
        MenuEntry.Section("With agent"),
        MenuEntry.Item("Unavailable", { ran += "unavailable" }, disabledReason = "The worktree's folder is missing"),
        MenuEntry.Separator,
        MenuEntry.Item("Delete worktree…", { ran += "delete" }, danger = true),
    )

    @Test
    fun `the keyboard moves into a submenu and runs its item`() = runComposeUiTest {
        var expanded by mutableStateOf(true)
        setContent { MaterialTheme { TaxilaneMenu(expanded = expanded, onDismiss = { expanded = false }, entries = entries(), focusFirst = true) } }

        onNodeWithText("Open in Herdr").performKeyInput { pressKey(Key.DirectionDown) }
        onNodeWithText("Open in Herdr").performKeyInput { pressKey(Key.DirectionRight) }
        onNodeWithText("Codex").assertIsDisplayed()
        onNode(hasText("Claude") and isSelected()).assertIsDisplayed()
        onNodeWithText("Claude").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()

        assertEquals(listOf("orca:Claude"), ran)
        assertFalse(expanded)
    }

    @Test
    fun `escape closes the submenu, then the menu, without running anything`() = runComposeUiTest {
        var expanded by mutableStateOf(true)
        setContent { MaterialTheme { TaxilaneMenu(expanded = expanded, onDismiss = { expanded = false }, entries = entries(), focusFirst = true) } }

        onNodeWithText("Open in Herdr").performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionRight)
        }
        onNodeWithText("Codex").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithText("Codex").assertDoesNotExist()
        assertTrue(expanded)

        onNodeWithText("Open in Herdr").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()

        assertFalse(expanded)
        assertTrue(ran.isEmpty())
    }

    @Test
    fun `arrows skip sections, separators and disabled items`() = runComposeUiTest {
        var expanded by mutableStateOf(true)
        setContent { MaterialTheme { TaxilaneMenu(expanded = expanded, onDismiss = { expanded = false }, entries = entries(), focusFirst = true) } }

        onNodeWithText("Open in Herdr").performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
        }
        waitForIdle()

        assertEquals(listOf("delete"), ran)
    }

    @Test
    fun `a disabled item explains why and doesn't run`() = runComposeUiTest {
        setContent { MaterialTheme { TaxilaneMenu(expanded = true, onDismiss = {}, entries = entries()) } }

        onNode(
            hasText("Unavailable") and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "The worktree's folder is missing"),
        ).assertExists()
        onNodeWithText("Unavailable").performClick()

        assertTrue(ran.isEmpty())
    }

    @Test
    fun `a submenu entry that is an action runs on click`() = runComposeUiTest {
        var expanded by mutableStateOf(true)
        setContent { MaterialTheme { TaxilaneMenu(expanded = expanded, onDismiss = { expanded = false }, entries = entries()) } }

        onNodeWithText("Open in Orca").performClick()
        waitForIdle()

        assertEquals(listOf("orca"), ran)
        assertFalse(expanded)
    }

    @Test
    fun `the window's escape closes the topmost menu first`() = runComposeUiTest {
        var expanded by mutableStateOf(true)
        setContent { MaterialTheme { TaxilaneMenu(expanded = expanded, onDismiss = { expanded = false }, entries = entries()) } }
        onNodeWithText("Open in Orca").performMouseInput { moveTo(center) }
        onNodeWithText("Codex").assertIsDisplayed()

        assertTrue(OpenMenus.handleEscape(now = Long.MAX_VALUE))
        waitForIdle()
        onNodeWithText("Codex").assertDoesNotExist()
        assertTrue(expanded)

        assertTrue(OpenMenus.handleEscape(now = Long.MAX_VALUE))
        waitForIdle()
        assertFalse(expanded)
    }

    @Test
    fun `a disabled item doesn't run when a screen reader activates it`() = runComposeUiTest {
        setContent { MaterialTheme { TaxilaneMenu(expanded = true, onDismiss = {}, entries = entries()) } }

        onNodeWithText("Unavailable").performSemanticsAction(SemanticsActions.OnClick)

        assertTrue(ran.isEmpty())
    }

    @Test
    fun `without a focused entry, down goes to the first one and up to the last`() = runComposeUiTest {
        var expanded by mutableStateOf(true)
        setContent { MaterialTheme { TaxilaneMenu(expanded = expanded, onDismiss = { expanded = false }, entries = entries()) } }
        fun press(key: Key) {
            onNodeWithText("Open in Herdr").performKeyInput {
                pressKey(key)
                pressKey(Key.Enter)
            }
            waitForIdle()
        }

        press(Key.DirectionDown)
        expanded = true
        waitForIdle()
        press(Key.DirectionUp)

        assertEquals(listOf("herdr", "delete"), ran)
    }

    @Test
    fun `arrows do nothing in a menu with nothing to run`() = runComposeUiTest {
        val entries = listOf(MenuEntry.Item("Unavailable", { ran += "unavailable" }, disabledReason = "Nothing to open"))
        setContent { MaterialTheme { TaxilaneMenu(expanded = true, onDismiss = { ran += "closed" }, entries = entries, focusFirst = true) } }

        onNodeWithText("Unavailable").performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
        }

        assertTrue(ran.isEmpty())
    }

    @Test
    fun `a submenu that isn't an action opens on click`() = runComposeUiTest {
        val entries = listOf(MenuEntry.Submenu("Open in Orca", listOf(MenuEntry.Item("Claude", { ran += "orca:Claude" }))))
        setContent { MaterialTheme { TaxilaneMenu(expanded = true, onDismiss = {}, entries = entries) } }

        onNodeWithText("Open in Orca").performClick()
        onNodeWithText("Claude").performClick()

        assertEquals(listOf("orca:Claude"), ran)
    }

    @Test
    fun `a menu opens at the pointer when it has an offset`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                Box(Modifier.size(20.dp)) {
                    TaxilaneMenu(expanded = true, onDismiss = {}, entries = entries(), offset = IntOffset(120, 90))
                }
            }
        }

        val item = onNodeWithText("Open in Herdr").getBoundsInRoot()
        with(density) {
            assertTrue(item.left >= 120.toDp())
            assertTrue(item.top >= 90.toDp())
        }
    }

    @Test
    fun `a menu without room below its anchor opens above it`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.align(Alignment.BottomStart).size(20.dp).testTag("anchor")) {
                        TaxilaneMenu(expanded = true, onDismiss = {}, entries = entries())
                    }
                }
            }
        }

        assertTrue(onNodeWithText("Delete worktree…").getBoundsInRoot().bottom <= onNodeWithTag("anchor").getBoundsInRoot().top)
    }

    @Test
    fun `the window's escape is left alone with no menu open and swallowed right after one closed`() {
        assertFalse(OpenMenus.handleEscape(now = Long.MAX_VALUE))

        OpenMenus.closedByEscape()
        assertTrue(OpenMenus.handleEscape())
    }
}

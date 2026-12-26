package dev.taxilane.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import dev.taxilane.ui.isMacOs
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class KeyboardShortcutsUiTest {

    private val shortcutKey = if (isMacOs) Key.MetaLeft else Key.CtrlLeft
    private var runs = 0

    private fun ComposeUiTest.press(shortcut: Modifier, keys: KeyInjectionScope.() -> Unit) {
        setContent { Box(shortcut.size(20.dp).testTag("target").focusable()) }
        onNodeWithTag("target").requestFocus()
        onNodeWithTag("target").performKeyInput(keys)
    }

    @Test
    fun `both enter keys run the action and other keys don't`() = runComposeUiTest {
        press(Modifier.onEnterKey { runs++ }) {
            pressKey(Key.Enter)
            pressKey(Key.NumPadEnter)
            pressKey(Key.A)
        }

        assertEquals(2, runs)
    }

    @Test
    fun `a disabled enter key runs nothing`() = runComposeUiTest {
        press(Modifier.onEnterKey(enabled = false) { runs++ }) { pressKey(Key.Enter) }

        assertEquals(0, runs)
    }

    @Test
    fun `only the shortcut key with N, without shift, adds an item`() = runComposeUiTest {
        press(Modifier.onNewItemShortcut { runs++ }) {
            pressKey(Key.N)
            withKeyDown(shortcutKey) { pressKey(Key.A) }
            withKeyDown(shortcutKey) { withKeyDown(Key.ShiftLeft) { pressKey(Key.N) } }
        }
        assertEquals(0, runs)

        onNodeWithTag("target").performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.N) } }
        assertEquals(1, runs)
    }

    @Test
    fun `a disabled new item shortcut adds nothing`() = runComposeUiTest {
        press(Modifier.onNewItemShortcut(enabled = false) { runs++ }) { withKeyDown(shortcutKey) { pressKey(Key.N) } }

        assertEquals(0, runs)
    }
}

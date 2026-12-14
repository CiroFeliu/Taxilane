package dev.taxilane.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlatformTest {

    @Test
    fun `the shortcut modifier is the command key on macOS and Ctrl elsewhere`() {
        assertTrue(isShortcutModifier(meta = true, ctrl = false, mac = true))
        assertFalse(isShortcutModifier(meta = false, ctrl = true, mac = true))
        assertTrue(isShortcutModifier(meta = false, ctrl = true, mac = false))
        assertFalse(isShortcutModifier(meta = true, ctrl = false, mac = false))
    }
}

package dev.taxilane.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WindowActivityTest {

    @Test
    fun `a window is hidden unless shown, and focused only when it has the focus`() {
        assertEquals(WindowActivity.HIDDEN, WindowActivity.of(shown = false, focused = true))
        assertEquals(WindowActivity.FOCUSED, WindowActivity.of(shown = true, focused = true))
        assertEquals(WindowActivity.UNFOCUSED, WindowActivity.of(shown = true, focused = false))
        assertTrue(WindowActivity.UNFOCUSED.isShown)
        assertFalse(WindowActivity.HIDDEN.isShown)
    }
}

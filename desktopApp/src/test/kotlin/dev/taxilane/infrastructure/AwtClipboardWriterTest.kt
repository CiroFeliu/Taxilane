package dev.taxilane.infrastructure

import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AwtClipboardWriterTest {

    @Test
    fun `the text reaches the clipboard`() {
        val clipboard = Clipboard("test")

        assertTrue(AwtClipboardWriter { clipboard }.write("cd /projects/app").isSuccess)

        assertEquals("cd /projects/app", clipboard.getData(DataFlavor.stringFlavor))
    }

    @Test
    fun `a clipboard that can't be used is a failure`() {
        assertTrue(AwtClipboardWriter { error("no display") }.write("text").isFailure)
    }
}

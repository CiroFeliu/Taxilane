package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class PrintableTextTest {

    @Test
    fun `controls, formats and line or paragraph separators are escaped`() {
        assertEquals("a\\u001bb\\u202ec\\u2028d\\u2029", printable("a\u001Bb\u202Ec\u2028d\u2029"))
    }

    @Test
    fun `both chars of an invisible character outside the basic plane are escaped`() {
        assertEquals("a\\udb40\\udc67b", printable("a\uDB40\uDC67b"))
    }

    @Test
    fun `visible characters are kept, also outside the basic plane`() {
        assertEquals("ma\u00F1ana \uD83C\uDFF4", printable("ma\u00F1ana \uD83C\uDFF4"))
    }

    @Test
    fun `characters ignored by default and blank letters are escaped`() {
        val invisible = listOf("\u034F", "\u115F", "\u1160", "\u17B4", "\u180B", "\u180F", "\u2800", "\u3164", "\uFE00", "\uFE0E", "\uFFA0", "\uFFF0")

        invisible.forEach { assertEquals("a\\u%04xb".format(it.single().code), printable("a${it}b")) }
        assertEquals("a\\udb40\\udd00", printable("a\uDB40\uDD00"))
    }

    @Test
    fun `the emoji selector is kept where an emoji needs it`() {
        listOf("\u2699\uFE0F tools", "\uD83C\uDFF7\uFE0F labels", "1\uFE0F\u20E3 first", "#\uFE0F\u20E3", "*\uFE0F\u20E3").forEach {
            assertEquals(it, printable(it))
        }
    }

    @Test
    fun `the emoji selector is escaped anywhere else`() {
        assertEquals("pro\\ufe0fduct", printable("pro\uFE0Fduct"))
        assertEquals("v1\\ufe0f", printable("v1\uFE0F"))
        assertEquals("v1\\ufe0fa", printable("v1\uFE0Fa"))
        assertEquals("a\\ufe0f\u20E3", printable("a\uFE0F\u20E3"))
        assertEquals("\\ufe0f", printable("\uFE0F"))
        assertEquals("\uD83D\uDE00\\ufe0f", printable("\uD83D\uDE00\uFE0F"))
        assertEquals("\u2699\uFE0F\\ufe0f", printable("\u2699\uFE0F\uFE0F"))
    }

    @Test
    fun `the line breaks of a text of several lines are kept`() {
        assertEquals("fatal: a\\u202e\nhint: b\\u3164\\u000dc", printableLines("fatal: a\u202E\r\nhint: b\u3164\rc"))
    }
}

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
}

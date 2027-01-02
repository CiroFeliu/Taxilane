package dev.taxilane.infrastructure

import dev.taxilane.domain.model.EnvironmentCommand
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class HiddenValuesTest {

    private fun json(text: String): String = JsonPrimitive(text).toString()

    @Test
    fun `no values leave a text as it is`() {
        assertEquals("exit code 2 for A=b", HiddenValues.NONE.hide("exit code 2 for A=b"))
        assertEquals("", HiddenValues(listOf(""), jsonDepth = 2).hide(""))
        assertEquals("kept", HiddenValues(listOf("", " "), jsonDepth = 2).hide("kept"))
    }

    @Test
    fun `every occurrence of a value is hidden, also trimmed`() {
        val values = HiddenValues(listOf(" made-up value "), jsonDepth = 0)

        assertEquals("a <hidden> b <hidden>", values.hide("a  made-up value  b made-up value"))
    }

    @Test
    fun `overlapping values become one placeholder`() {
        val values = HiddenValues(listOf("made-up-one", "one-made-up", "up"), jsonDepth = 0)

        assertEquals("<hidden> and <hidden>", values.hide("made-up-one-made-up and up"))
    }

    @Test
    fun `a value is hidden as many times escaped as the depth says`() {
        val value = "C:\\made-up \"quoted\""
        val once = json(value)
        val twice = json(once)

        assertEquals("<hidden> \"<hidden>\" \"\\\"<hidden>\"\"", HiddenValues(listOf(value), jsonDepth = 2).hide("$value $once $twice"))
        assertFalse("<hidden>" == HiddenValues(listOf(value), jsonDepth = 0).hide(once.removeSurrounding("\"")))
    }

    @Test
    fun `a value with slashes is hidden when JSON escapes them too`() {
        val values = HiddenValues(listOf("postgres://app:made-up-password@db.example.test/app"), jsonDepth = 2)
        val once = "postgres:\\/\\/app:made-up-password@db.example.test\\/app"
        val twice = "postgres:\\\\/\\\\/app:made-up-password@db.example.test\\\\/app"

        assertEquals("{\"given\":\"<hidden>\"} and <hidden>", values.hide("{\"given\":\"$once\"} and $twice"))
        assertEquals(once, HiddenValues(listOf("postgres://app:made-up-password@db.example.test/app"), jsonDepth = 0).hide(once))
    }

    @Test
    fun `a very short value hides the whole path, name or number it is part of`() {
        val line = EnvironmentCommand.launchLine(listOf("ROOT" to "/", "PORT" to "80", "TRIMMED" to "  ab  ", "LONG" to "made"), "claude", usesPowerShell = false)

        assertEquals("can't open <hidden>: <hidden>, port <hidden>", HiddenValues.of(line).hide("can't open /srv/app for ab: made-up, port 8080"))
        assertEquals("see file:<hidden> and <hidden>", HiddenValues(listOf("app"), jsonDepth = 0).hide("see file:///srv/app/notes and C:\\Users\\jane\\app"))
    }

    @Test
    fun `a value is hidden in the extra form its tool writes`() {
        val values = HiddenValues(listOf(" made-up "), jsonDepth = 0) { it.trim().reversed() }

        assertEquals("<hidden> and <hidden>", values.hide("made-up and pu-edam"))
    }

    @Test
    fun `a launch line's values are hidden as given, as written in the line and inside JSON`() {
        listOf(false, true).forEach { usesPowerShell ->
            val line = EnvironmentCommand.launchLine(listOf("QUOTED" to "it's \"made-up\""), "claude", usesPowerShell)
            val argv = json(line.text)
            val text = "given it's \"made-up\", line ${line.text}, argv $argv, nested ${json(argv)}"

            val hidden = HiddenValues.of(line).hide(text)

            assertFalse("made-up" in hidden, hidden)
            assertEquals(4, Regex("<hidden>").findAll(hidden).count(), hidden)
        }
    }
}

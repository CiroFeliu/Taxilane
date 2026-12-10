package dev.taxilane.infrastructure

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HerdrAppSettingsFileTest {
    private val home = Files.createTempDirectory("herdr-app-settings").toFile()
    private val appHome = File(home, ".config/herdr-app").apply { mkdirs() }

    @AfterTest
    fun cleanUp() {
        home.deleteRecursively()
    }

    private fun settings(variables: Map<String, String> = emptyMap()) = HerdrAppSettingsFile(variables::get, home.path)

    private fun write(text: String, folder: File = appHome) = File(folder, "settings.json").writeText(text)

    @Test
    fun `alerts are on unless the settings turn sounds off`() {
        assertTrue(settings().alertsOn())
        write("""{"zoom": 1.0}""")
        assertTrue(settings().alertsOn())
        write("""{"sounds": {"done": "ding.mp3"}}""")
        assertTrue(settings().alertsOn())
        write("""{"sounds": {"enabled": true}}""")
        assertTrue(settings().alertsOn())
        write("""{"sounds": {"enabled": false}}""")
        assertFalse(settings().alertsOn())
    }

    @Test
    fun `unreadable settings leave the alerts on`() {
        write("not json")
        assertTrue(settings().alertsOn())
        write("""["sounds"]""")
        assertTrue(settings().alertsOn())
        write("""{"sounds": {"enabled": "no"}}""")
        assertTrue(settings().alertsOn())
    }

    @Test
    fun `the app's home variable picks another folder`() {
        val other = File(home, "other").apply { mkdirs() }
        write("""{"sounds": {"enabled": false}}""", other)

        assertEquals(File(other, "settings.json").path, settings(mapOf("HERDR_APP_HOME" to other.path)).settingsPath())
        assertFalse(settings(mapOf("HERDR_APP_HOME" to other.path)).alertsOn())
        assertEquals(File(appHome, "settings.json").path, settings(mapOf("HERDR_APP_HOME" to " ")).settingsPath())
    }
}

package dev.taxilane.infrastructure

import dev.taxilane.domain.io.HerdrAppConfigSource
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HerdrAppSettingsFileTest {

    private val home = Files.createTempDirectory("herdr-app-home").toFile()

    @AfterTest
    fun cleanUp() {
        home.deleteRecursively()
    }

    private fun settings(environment: Map<String, String> = emptyMap()) =
        HerdrAppSettingsFile(environmentVariable = { environment[it] }, userHome = home.path)

    private fun writeSettings(content: String, folder: File = File(home, ".config/herdr-app")) {
        folder.mkdirs()
        File(folder, "settings.json").writeText(content)
    }

    @Test
    fun `the folder set in the app's settings is expanded from the home`() {
        writeSettings("""{"zoom": 1, "worktrees": {"directory": "~/Developer/worktrees"}}""")

        assertEquals(File(home, "Developer/worktrees").path, settings().worktreesRoot())
    }

    @Test
    fun `an absolute folder is kept and the home itself is expanded`() {
        writeSettings("""{"worktrees": {"directory": "/srv/worktrees"}}""")
        assertEquals("/srv/worktrees", settings().worktreesRoot())

        writeSettings("""{"worktrees": {"directory": "~"}}""")
        assertEquals(home.path, settings().worktreesRoot())

        writeSettings("""{"worktrees": {"directory": "~\\trees"}}""")
        assertEquals(File(home, "trees").path, settings().worktreesRoot())
    }

    @Test
    fun `the default folder is used when the settings don't set one`() {
        val default = File(home, ".herdr/worktrees").path
        assertEquals(default, settings().worktreesRoot())
        listOf(
            """{"zoom": 1}""",
            """{"worktrees": []}""",
            """{"worktrees": {"directory": 3}}""",
            """{"worktrees": {"directory": "  "}}""",
        ).forEach { content ->
            writeSettings(content)

            assertEquals(default, settings().worktreesRoot(), content)
        }
    }

    @Test
    fun `settings that can't be read give no folder rather than the default`() {
        listOf("not json", "[]").forEach { content ->
            writeSettings(content)

            assertNull(settings().worktreesRoot(), content)
        }
    }

    @Test
    fun `a null folder or a settings path that is a folder gives the default`() {
        val default = File(home, ".herdr/worktrees").path
        writeSettings("""{"worktrees": {"directory": null}}""")
        assertEquals(default, settings().worktreesRoot())

        File(home, ".config/herdr-app/settings.json").delete()
        File(home, ".config/herdr-app/settings.json").mkdirs()
        assertEquals(default, settings().worktreesRoot())
    }

    @Test
    fun `the default source has no folder`() {
        assertNull(HerdrAppConfigSource.NONE.worktreesRoot())
    }

    @Test
    fun `HERDR_APP_HOME moves the settings file`() {
        val custom = File(home, "custom-app")
        writeSettings("""{"worktrees": {"directory": "/srv/app-trees"}}""", custom)

        assertEquals("/srv/app-trees", settings(mapOf("HERDR_APP_HOME" to custom.path)).worktreesRoot())
        assertEquals(File(home, ".config/herdr-app/settings.json").path, settings(mapOf("HERDR_APP_HOME" to " ")).settingsPath())
    }
}

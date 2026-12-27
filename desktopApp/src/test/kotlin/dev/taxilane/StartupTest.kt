package dev.taxilane

import dev.taxilane.smoke.SMOKE_TEST_REPORT_VARIABLE
import dev.taxilane.domain.FakeUserFolderStore
import dev.taxilane.domain.usecase.MigrateUserFolderUseCase
import dev.taxilane.infrastructure.JsonLanguagePreferenceRepository
import dev.taxilane.infrastructure.JsonSettingsFile
import java.nio.file.Path
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StartupTest {

    private val home = createTempDirectory("startup-test")
    private val folders = MigrateUserFolderUseCase(home.toString(), FakeUserFolderStore())
    private val legacy = folders.legacyFolder
    private val current = folders.folder
    private val reports = mutableListOf<String>()

    private fun languageAt(settings: Path) = JsonLanguagePreferenceRepository(JsonSettingsFile(settings)).load()

    @Test
    fun `the ShogunAi folder is moved before the window opens`() {
        val store = FakeUserFolderStore(mutableSetOf(legacy))

        assertTrue(userFolderReady(home.toString(), store, ::languageAt, reports::add))
        assertEquals(listOf(legacy to current), store.moves)
        assertEquals(emptyList(), reports)
    }

    @Test
    fun `a running ShogunAi is reported in English by default`() {
        val store = FakeUserFolderStore(mutableSetOf(legacy), lockedFiles = mutableSetOf("$legacy/app.lock"))

        assertFalse(userFolderReady(home.toString(), store, ::languageAt, reports::add))
        assertEquals(listOf("ShogunAi is running and still uses $legacy. Quit ShogunAi and open Taxilane again."), reports)
    }

    @Test
    fun `the error follows the language chosen in ShogunAi`() {
        Files.createDirectories(home.resolve(".shogunai"))
        home.resolve(".shogunai/settings.json").writeText("""{ "language": "SPANISH" }""")
        val store = FakeUserFolderStore(mutableSetOf(legacy), failure = java.io.IOException("Permission denied"))

        assertFalse(userFolderReady(home.toString(), store, ::languageAt, reports::add))
        assertEquals(
            listOf("Taxilane no ha podido mover $legacy a $current: Permission denied. Las dos carpetas se han quedado como estaban."),
            reports,
        )
    }

    private val calls = mutableListOf<String>()
    private val macProperties = listOf("apple.laf.useScreenMenuBar", "apple.awt.application.name").associateWith(System::getProperty)

    @AfterTest
    fun restoreMacProperties() = macProperties.forEach { (name, value) ->
        if (value == null) System.clearProperty(name) else System.setProperty(name, value)
    }

    private fun start(vararg arguments: String, report: String? = null, folderReady: Boolean = true) = StartActions(
        commandLine = { calls += "cli $it"; 3 },
        smokeTest = { calls += "smoke $it"; 4 },
        prepareUserFolder = { calls += "folder"; folderReady },
        openWindow = { calls += "window" },
        exit = { calls += "exit $it" },
    ).start(arguments.toList(), mapOf(SMOKE_TEST_REPORT_VARIABLE to report)::get)

    @Test
    fun `arguments run the command line and exit with its status`() {
        start("status", report = "/tmp/report.json")

        assertEquals(listOf("cli [status]", "exit 3"), calls)
    }

    @Test
    fun `the packaged smoke test runs instead of the window`() {
        start(report = "/tmp/report.json")

        assertEquals(listOf("smoke /tmp/report.json", "exit 4"), calls)
    }

    @Test
    fun `without arguments the window opens, ignoring the one the Dock adds`() {
        start("-psn_0_12345")

        assertEquals(listOf("folder", "window"), calls)
        assertEquals("Taxilane", System.getProperty("apple.awt.application.name"))
    }

    @Test
    fun `a user folder that isn't ready ends the app`() {
        start(folderReady = false)

        assertEquals(listOf("folder", "exit 1"), calls)
    }

    @Test
    fun `an unreadable language reports the error in English`() {
        val store = FakeUserFolderStore(mutableSetOf(legacy), lockedFiles = mutableSetOf("$legacy/app.lock"))

        assertFalse(userFolderReady(home.toString(), store, { error("malformed") }, reports::add))
        assertTrue(reports.single().startsWith("ShogunAi is running"))
    }
}

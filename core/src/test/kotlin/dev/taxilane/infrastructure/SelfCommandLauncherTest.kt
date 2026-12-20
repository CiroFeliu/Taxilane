package dev.taxilane.infrastructure

import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.DiagnosticKind
import dev.taxilane.domain.model.HostOs
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SelfCommandLauncherTest {
    private val recorded = mutableListOf<DiagnosticEntry>()
    private val log = object : DiagnosticsLog {
        override fun record(entry: DiagnosticEntry) {
            recorded += entry
        }

        override fun recent(limit: Int) = recorded.takeLast(limit)
    }
    private val now = Instant.parse("2026-01-01T10:00:00Z")

    private fun launcher(os: HostOs = HostOs.current(), process: OwnProcess = onJvm()) = SelfCommandLauncher(os, process, { log }, { now })

    private fun onJvm(javaHome: String = "/opt/jdk", mainClass: String = "dev.taxilane.cli.MainKt") =
        OwnProcess(appLauncher = null, javaHome, "/opt/taxilane/lib/*", mainClass)

    @Test
    fun `the packaged app runs its own launcher, since its runtime has no java`() {
        val app = onJvm().copy(appLauncher = "/Applications/Taxilane.app/Contents/MacOS/Taxilane")

        assertEquals(
            listOf("/Applications/Taxilane.app/Contents/MacOS/Taxilane", "hook", "notify-pending"),
            launcher(HostOs.MACOS, app).command(listOf("hook", "notify-pending")),
        )
    }

    @Test
    fun `without an app launcher the command runs the same JVM and class path`() {
        assertEquals(
            listOf("/opt/jdk/bin/java", "-cp", "/opt/taxilane/lib/*", "dev.taxilane.cli.MainKt", "hook", "notify-pending"),
            launcher(HostOs.LINUX).command(listOf("hook", "notify-pending")).map { it.replace('\\', '/') },
        )
        assertEquals("/opt/jdk/bin/java.exe", launcher(HostOs.WINDOWS).command(emptyList()).first().replace('\\', '/'))
    }

    @Test
    fun `a command is started without waiting for it`() {
        launcher(process = onJvm(javaHome = System.getProperty("java.home"), mainClass = "-version")).startInBackground(emptyList())

        assertEquals(emptyList(), recorded)
    }

    @Test
    fun `a command that can't start is recorded by its name, without its arguments`() {
        launcher(process = onJvm(javaHome = "/opt/runtime-without-bin")).startInBackground(listOf("hook", "herdr-state", "w1:p1", "--session", "963d9441"))

        val entry = recorded.single()
        assertEquals(DiagnosticKind.BACKGROUND_TASK, entry.kind)
        assertEquals(now, entry.timestamp)
        assertTrue(entry.message.startsWith("Couldn't start 'taxilane hook herdr-state' in the background: "), entry.message)
        assertFalse("963d9441" in entry.message || "w1:p1" in entry.message, entry.message)
    }

    @Test
    fun `the current process is described from the JVM's properties`() {
        val current = OwnProcess.current()

        assertEquals(System.getProperty("jpackage.app-path"), current.appLauncher)
        assertEquals(System.getProperty("java.home"), current.javaHome)
        assertEquals("dev.taxilane.cli.MainKt", current.mainClass)
    }
}

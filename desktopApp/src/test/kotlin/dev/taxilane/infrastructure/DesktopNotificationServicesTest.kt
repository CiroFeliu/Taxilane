package dev.taxilane.infrastructure

import kotlin.test.assertTrue
import dev.taxilane.diagnostics.FakeDiagnosticsLog
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.io.SystemNotification
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.model.AppRequest
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.NotificationPreferences
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopNotificationServicesTest {
    private val home = Files.createTempDirectory("desktop-notifications").toFile()
    private val files = TaxilaneFiles(home.path)

    @AfterTest
    fun cleanUp() {
        home.deleteRecursively()
    }

    @Test
    fun `the watch reads the saved switches and a click leaves an open-worktree request`() {
        val environment = SystemHostEnvironment(HostOs.LINUX, emptyMap(), home.path, loginShell = null)
        val settings = JsonSettingsFile(files.settings)
        JsonNotificationPreferenceRepository(settings).save(NotificationPreferences(blocked = false, done = true))

        val watch = desktopAgentNotifications(environment, FakeShellCommandExecutor(), settings, FakeDiagnosticsLog()) { AppLanguage.ENGLISH }
        watch.onClick(AppRequest.openWorktree(1_000, "api", "/home/dev/projects/TASK-1"))

        assertEquals(NotificationPreferences(blocked = false, done = true), watch.preferences)
        assertEquals(listOf(AppRequest.openWorktree(1_000, "api", "/home/dev/projects/TASK-1")), FileAppRequestChannel(files.appRequests).receive(1_000))
    }

    @Test
    fun `the resources folder and Java home come from the system properties`() {
        val asked = mutableListOf<String>()
        val environment = SystemHostEnvironment(HostOs.LINUX, emptyMap(), home.path, loginShell = null)

        desktopNotificationServices(environment, FakeShellCommandExecutor(), JsonSettingsFile(files.settings), FakeDiagnosticsLog()) { asked += it; null }

        assertEquals(listOf("compose.application.resources.dir", "java.home"), asked)
    }

    @Test
    fun `a helper that fails is recorded in the app's diagnostics log`() = runTest {
        val resources = File(home, "resources")
        File(resources, "Taxilane Notifications.app/Contents/MacOS").mkdirs()
        File(resources, "Taxilane Notifications.app/Contents/MacOS/taxilane-notifier").writeText("")
        val environment = SystemHostEnvironment(HostOs.MACOS, emptyMap(), home.path, loginShell = null)
        val log = FakeDiagnosticsLog()
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, 3, "") }
        val properties = mapOf("compose.application.resources.dir" to resources.path, "java.home" to "/opt/jdk")

        desktopNotificationServices(environment, executor, JsonSettingsFile(files.settings), log, properties::get)
            .notifier.show(SystemNotification("Claude needs you", "api", "Open", AppRequest.openWorktree(1_000, "api", "/home/dev/projects/TASK-1"))) {}

        assertEquals(listOf("Notification helper exited with 3: notification permission denied"), log.entries.map { it.message })
    }

    @Test
    fun `on Windows the notifications come from the tray`() {
        val environment = SystemHostEnvironment(HostOs.WINDOWS, emptyMap(), home.path, loginShell = null)

        val services = desktopNotificationServices(environment, FakeShellCommandExecutor(), JsonSettingsFile(files.settings), FakeDiagnosticsLog()) { null }

        assertTrue(services.notifier is TrayNotifier)
    }
}

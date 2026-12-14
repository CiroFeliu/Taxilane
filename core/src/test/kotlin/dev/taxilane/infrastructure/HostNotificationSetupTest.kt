package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.io.NoSystemNotifier
import dev.taxilane.domain.io.SystemNotification
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.model.AppRequest
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.NotificationPreferences
import dev.taxilane.domain.model.PendingSession
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class HostNotificationSetupTest {
    private val home = Files.createTempDirectory("host-notification-setup").toFile()

    @AfterTest
    fun cleanUp() {
        home.deleteRecursively()
    }

    private fun setup(
        os: HostOs = HostOs.current(),
        javaHome: String = "/opt/jdk",
        mainClass: String = "dev.taxilane.cli.MainKt",
        executor: FakeShellCommandExecutor = FakeShellCommandExecutor(),
    ) = HostNotificationSetup(SystemHostEnvironment(os, emptyMap(), home.path, loginShell = null), TaxilaneFiles(home.path), executor, javaHome, "/opt/taxilane/lib/*", mainClass)

    @Test
    fun `a helper that fails is recorded in the diagnostics log without the home folder`() = runTest {
        val helper = File(home, "Applications/Taxilane.app/Contents/app/resources/Taxilane Notifications.app/Contents/MacOS/taxilane-notifier")
        helper.parentFile.mkdirs()
        helper.writeText("")
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, 126, "${helper.path}: Permission denied") }

        setup(HostOs.MACOS, executor = executor).notifier
            .show(SystemNotification("Claude needs you", "api", "Open", AppRequest.openWorktree(1_000, "api", "/home/dev/projects/TASK-1"))) {}

        val logged = File(home, ".taxilane/logs/diagnostics.log").readText()
        assertTrue("NOTIFICATION_FAILED" in logged && "Notification helper exited with 126" in logged, logged)
        assertFalse(home.path in logged, logged)
    }

    @Test
    fun `the background command runs the same JVM and class path`() {
        assertEquals(
            listOf("/opt/jdk/bin/java", "-cp", "/opt/taxilane/lib/*", "dev.taxilane.cli.MainKt", "hook", "notify-pending"),
            setup(HostOs.LINUX).command(listOf("hook", "notify-pending")).map { it.replace('\\', '/') },
        )
        assertEquals("/opt/jdk/bin/java.exe", setup(HostOs.WINDOWS).command(emptyList()).first().replace('\\', '/'))
    }

    @Test
    fun `a background command is started without waiting for it`() {
        setup(javaHome = System.getProperty("java.home"), mainClass = "-version").startInBackground(emptyList())
    }

    @Test
    fun `the command line checks the helper of the installed app`() {
        assertNull(setup(HostOs.LINUX).notificationHelper())
        assertNotNull(setup(HostOs.MACOS).notificationHelper())
    }

    @Test
    fun `the command line never notifies on Windows`() {
        assertSame(NoSystemNotifier, setup(HostOs.WINDOWS).notifier)
    }

    @Test
    fun `the pending store and preferences live in the Taxilane folder`() = runTest {
        val setup = setup()
        setup.preferences.save(NotificationPreferences(blocked = false, done = true))
        setup.pending.update { listOf<PendingSession>() to Unit }
        setup.pause(1)
        setup.runners.read()
        assertIs<RenderedNotificationImages>(setup.images)

        assertEquals(NotificationPreferences(blocked = false, done = true), setup.preferences.load())
        assertEquals(AppLanguage.ENGLISH, setup.language.load())
        assertEquals(true, File(home, ".taxilane/settings.json").isFile)
    }
}

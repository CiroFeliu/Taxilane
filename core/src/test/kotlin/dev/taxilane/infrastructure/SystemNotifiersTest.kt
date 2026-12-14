package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.io.NoSystemNotifier
import dev.taxilane.domain.io.SystemNotification
import dev.taxilane.domain.io.SystemNotifier
import dev.taxilane.domain.model.AppRequest
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.DiagnosticKind
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallationFinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.Instant
import kotlin.time.Duration.Companion.seconds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SystemNotifiersTest {
    private val click = AppRequest.openWorktree(createdAt = 0, projectId = "api", worktreePath = "/home/dev/projects/TASK-1")
    private val notification = SystemNotification("Claude needs you", "feature/login · api", "Open", click)
    private val helperExecutable = "/Applications/Taxilane.app/Contents/app/resources/Taxilane Notifications.app/Contents/MacOS/taxilane-notifier"
    private val now = Instant.parse("2026-12-10T10:00:00Z")
    private val log = RecordingLog()

    private class RecordingLog : DiagnosticsLog {
        val entries = mutableListOf<DiagnosticEntry>()
        override fun record(entry: DiagnosticEntry) {
            entries += entry
        }
        override fun recent(limit: Int): List<DiagnosticEntry> = entries.takeLast(limit)
    }

    private fun macNotifier(executor: FakeShellCommandExecutor, helper: NotificationHelper = NotificationHelper(helperExecutable, null), requests: String = "/requests") =
        MacHelperNotifier(executor, helper, requests, log) { now }

    private class Named(val name: String) : SystemNotifier {
        override suspend fun show(notification: SystemNotification, onClick: () -> Unit) = Unit
    }

    @Test
    fun `each system gets its own notifier, or none`() {
        val mac = Named("mac")
        val linux = Named("linux")
        val windows = Named("windows")
        fun choose(os: HostOs) = chooseSystemNotifier(os, { mac }, { linux }, { windows })

        assertSame(mac, choose(HostOs.MACOS))
        assertSame(windows, choose(HostOs.WINDOWS))
        assertSame(linux, choose(HostOs.LINUX))
        assertSame(NoSystemNotifier, chooseSystemNotifier(HostOs.LINUX, { mac }, { null }, { windows }))
    }

    @Test
    fun `the helper is found in the resources folder first, then in the installed app`() {
        val dev = "/home/dev/projects/main-repo/desktopApp/build/resources"
        val devHelper = "$dev/Taxilane Notifications.app/Contents/MacOS/taxilane-notifier"
        val bundled = "/Applications/Taxilane.app/Contents/app/resources"

        assertEquals(
            NotificationHelper(devHelper, null),
            NotificationHelperLocator.locate(dev, "/opt/jdk", "/home/dev") { it == devHelper || it == helperExecutable },
        )
        assertEquals(
            NotificationHelper("$bundled/Taxilane Notifications.app/Contents/MacOS/taxilane-notifier", "/Applications/Taxilane.app"),
            NotificationHelperLocator.locate(bundled, "/opt/jdk", "/home/dev") { true },
        )
    }

    @Test
    fun `the command line finds the helper in the app it runs from, then in the Applications folders`() {
        val custom = "/opt/apps/Taxilane.app"
        val customHelper = "$custom/Contents/app/resources/Taxilane Notifications.app/Contents/MacOS/taxilane-notifier"
        val userHelper = "/home/dev/Applications/Taxilane.app/Contents/app/resources/Taxilane Notifications.app/Contents/MacOS/taxilane-notifier"

        assertEquals(
            NotificationHelper(customHelper, custom),
            NotificationHelperLocator.locate(null, "$custom/Contents/runtime/Contents/Home", "/home/dev") { true },
        )
        assertEquals(NotificationHelper(helperExecutable, "/Applications/Taxilane.app"), NotificationHelperLocator.locate(null, "/opt/jdk", "/home/dev") { it == helperExecutable })
        assertEquals(NotificationHelper(userHelper, "/home/dev/Applications/Taxilane.app"), NotificationHelperLocator.locate(null, "/opt/jdk", "/home/dev") { it == userHelper })
        assertNull(NotificationHelperLocator.locate(null, "C:\\jdk", "/home/dev") { false })
    }

    @Test
    fun `the helper check is only made on macOS and says whether the helper can run`() {
        val helper = NotificationHelper(helperExecutable, "/Applications/Taxilane.app")

        assertNull(NotificationHelperLocator.inspect(HostOs.LINUX, helper) { true })
        assertEquals(InstallationFinding.NotificationHelper(null, false), NotificationHelperLocator.inspect(HostOs.MACOS, null) { true })
        assertEquals(InstallationFinding.NotificationHelper(helperExecutable, true), NotificationHelperLocator.inspect(HostOs.MACOS, helper) { it == helperExecutable })
        assertEquals(InstallationFinding.NotificationHelper(helperExecutable, false), NotificationHelperLocator.inspect(HostOs.MACOS, helper) { false })
    }

    @Test
    fun `the installed helper is looked for on disk`() {
        val resources = Files.createTempDirectory("installed-helper").toFile()
        try {
            val executable = File(resources, "Taxilane Notifications.app/Contents/MacOS/taxilane-notifier")
            executable.parentFile.mkdirs()
            executable.writeText("")
            executable.setExecutable(true)

            assertEquals(
                InstallationFinding.NotificationHelper(executable.path.replace('\\', '/'), true),
                NotificationHelperLocator.installed(HostOs.MACOS, resources.path, "/opt/jdk", "/home/dev"),
            )
            assertNull(NotificationHelperLocator.installed(HostOs.LINUX, resources.path, "/opt/jdk", "/home/dev"))
        } finally {
            resources.deleteRecursively()
        }
    }

    @Test
    fun `the helper posts with the click request and opens the app it belongs to`() = runTest {
        val executor = FakeShellCommandExecutor()

        macNotifier(executor, NotificationHelper(helperExecutable, "/Applications/Taxilane.app"), "/home/dev/.taxilane/app-requests").show(notification) {}

        assertEquals(
            listOf(
                helperExecutable, "post",
                "--title", "Claude needs you",
                "--body", "feature/login · api",
                "--request", click.toJson(),
                "--requests-dir", "/home/dev/.taxilane/app-requests",
                "--app", "/Applications/Taxilane.app",
            ),
            executor.executedCommands.single(),
        )
    }

    @Test
    fun `the image goes to the helper as an attachment and to notify-send as its icon`() = runTest {
        val withImage = notification.copy(image = "/home/dev/.taxilane/notifications/images/needs-you-c.png")
        val helper = FakeShellCommandExecutor()
        val notifySend = FakeShellCommandExecutor()

        macNotifier(helper).show(withImage) {}
        NotifySendNotifier(notifySend, "notify-send", waitForClick = false).show(withImage) {}

        assertEquals(listOf("--image", "/home/dev/.taxilane/notifications/images/needs-you-c.png"), helper.executedCommands.single().takeLast(2))
        assertEquals("--icon=/home/dev/.taxilane/notifications/images/needs-you-c.png", notifySend.executedCommands.single()[2])
    }

    @Test
    fun `a helper outside an app bundle opens nothing and a helper that posts records nothing`() = runTest {
        val executor = FakeShellCommandExecutor()

        macNotifier(executor, NotificationHelper("/dev/helper", null)).show(notification) {}

        assertEquals("/requests", executor.executedCommands.single().last())
        assertEquals(emptyList(), log.entries)
    }

    @Test
    fun `a helper that can't be started is recorded without failing the notification`() = runTest {
        val executor = FakeShellCommandExecutor { command: List<String> -> throw CommandExecutionException(command, IOException("error=13, Permission denied")) }

        macNotifier(executor).show(notification) {}

        val entry = log.entries.single()
        assertEquals(DiagnosticKind.NOTIFICATION_FAILED, entry.kind)
        assertEquals(now, entry.timestamp)
        assertEquals("Notification helper couldn't be started: error=13, Permission denied", entry.message)
        assertTrue("feature/login" !in entry.message + entry.stackTrace, entry.stackTrace)
    }

    @Test
    fun `a helper that exits with a known code is recorded with its meaning`() = runTest {
        val meanings = mapOf(2 to "wrong arguments", 3 to "notification permission denied", 4 to "posting failed")

        meanings.forEach { (code, _) -> macNotifier(FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, code, "") }).show(notification) {} }

        assertEquals(
            meanings.map { (code, meaning) -> "Notification helper exited with $code: $meaning" },
            log.entries.map { it.message },
        )
        assertTrue(log.entries.all { it.kind == DiagnosticKind.NOTIFICATION_FAILED && it.stackTrace == null })
    }

    @Test
    fun `a helper that exits with another code is recorded with its error output`() = runTest {
        macNotifier(FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, 126, "  bad CPU type in executable\n") }).show(notification) {}
        macNotifier(FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, 1, " ") }).show(notification) {}

        assertEquals(
            listOf("Notification helper exited with 126: bad CPU type in executable", "Notification helper exited with 1"),
            log.entries.map { it.message },
        )
    }

    @Test
    fun `a helper that hangs or fails without a reason says so`() = runTest {
        macNotifier(FakeShellCommandExecutor { command: List<String> -> throw CommandExecutionException.TimedOut(command, 30.seconds) }).show(notification) {}
        macNotifier(FakeShellCommandExecutor { command: List<String> -> throw CommandExecutionException(command, IOException()) }).show(notification) {}

        assertEquals(
            listOf("Notification helper didn't finish within 30s", "Notification helper couldn't be started: IOException"),
            log.entries.map { it.message },
        )
    }

    @Test
    fun `a failure repeated right after itself is recorded once`() = runTest {
        val denied = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, 3, "") }
        val failed = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, 4, "") }

        listOf(denied, denied, failed, denied).forEach { macNotifier(it).show(notification) {} }
        log.record(DiagnosticEntry(now, DiagnosticKind.FREEZE, "Notification helper exited with 3: notification permission denied"))
        macNotifier(denied).show(notification) {}

        val deniedMessage = "Notification helper exited with 3: notification permission denied"
        val failedMessage = "Notification helper exited with 4: posting failed"
        val failure = DiagnosticKind.NOTIFICATION_FAILED
        assertEquals(
            listOf(failure to deniedMessage, failure to failedMessage, failure to deniedMessage, DiagnosticKind.FREEZE to deniedMessage, failure to deniedMessage),
            log.entries.map { it.kind to it.message },
        )
    }

    @Test
    fun `cancelling a post isn't recorded`() = runTest {
        val executor = FakeShellCommandExecutor { _: List<String> -> throw CancellationException("stop") }

        assertFailsWith<CancellationException> { macNotifier(executor).show(notification) {} }
        assertEquals(emptyList(), log.entries)
    }

    @Test
    fun `notify-send waits for the click and reports it`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "default\n") }
        var clicked = 0

        NotifySendNotifier(executor, "/usr/bin/notify-send", waitForClick = true).show(notification) { clicked++ }

        assertEquals(
            listOf("/usr/bin/notify-send", "--app-name=Taxilane", "--action=default=Open", "--wait", "--", "Claude needs you", "feature/login · api"),
            executor.executedCommands.single(),
        )
        assertEquals(1, clicked)
    }

    @Test
    fun `notify-send dismissed or failing reports no click`() = runTest {
        var clicked = 0
        NotifySendNotifier(FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "") }, "notify-send", waitForClick = true).show(notification) { clicked++ }
        NotifySendNotifier(FakeShellCommandExecutor { _: List<String> -> throw CommandExecutionException(listOf("notify-send"), IOException("x")) }, "notify-send", true)
            .show(notification) { clicked++ }

        assertEquals(0, clicked)
    }

    @Test
    fun `notify-send without waiting posts without an action`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, "default") }
        var clicked = 0

        NotifySendNotifier(executor, "notify-send", waitForClick = false).show(notification) { clicked++ }

        assertEquals(listOf("notify-send", "--app-name=Taxilane", "--", "Claude needs you", "feature/login · api"), executor.executedCommands.single())
        assertEquals(0, clicked)
    }

    @Test
    fun `cancellation reaches the caller`() = runTest {
        val executor = FakeShellCommandExecutor { _: List<String> -> throw CancellationException("stop") }

        assertFailsWith<CancellationException> { NotifySendNotifier(executor, "notify-send", false).show(notification) {} }
    }

    @Test
    fun `no notifier shows nothing`() = runTest {
        NoSystemNotifier.show(notification) { error("never") }
    }
}

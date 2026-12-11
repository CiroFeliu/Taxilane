package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.io.HostEnvironment
import dev.taxilane.domain.io.HostPath
import dev.taxilane.domain.io.NoSystemNotifier
import dev.taxilane.domain.io.SystemNotification
import dev.taxilane.domain.io.SystemNotifier
import dev.taxilane.domain.model.AppRequest
import dev.taxilane.domain.model.DiagnosticKind
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.HostPathSource
import dev.taxilane.domain.model.RunnerNotifications
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

class NotificationPortsTest {
    private val home = Files.createTempDirectory("notification-ports").toFile()
    private val bin = File(home, "bin").apply { mkdirs() }

    @AfterTest
    fun cleanUp() {
        home.deleteRecursively()
    }

    private fun environment(os: HostOs) = object : HostEnvironment {
        override val os = os
        override val home = this@NotificationPortsTest.home.path
        override val shell: String? = null
        override val path = HostPath(listOf(bin.path), HostPathSource.PROCESS)
        override val userBinFolders: List<String> = emptyList()
        override val applicationFolders: List<String> = emptyList()
        override val homebrewCaskrooms: List<String> = emptyList()
        override fun variable(name: String): String? = null
    }

    private object Tray : SystemNotifier {
        override suspend fun show(notification: SystemNotification, onClick: () -> Unit) = Unit
    }

    private val log = RotatingFileDiagnosticsLog(File(home, "logs").toPath())

    private fun ports(os: HostOs, executor: FakeShellCommandExecutor = FakeShellCommandExecutor(), isFile: (String) -> Boolean = { File(it).isFile }) =
        notificationPorts(environment(os), TaxilaneFiles(home.path), executor, null, "/opt/jdk", waitForClick = true, windows = { Tray }, diagnostics = log, isFile = isFile)

    @Test
    fun `macOS posts through the helper when it is installed`() {
        assertIs<MacHelperNotifier>(ports(HostOs.MACOS) { it.startsWith("/Applications/") }.notifier)
        assertSame(NoSystemNotifier, ports(HostOs.MACOS) { false }.notifier)
    }

    @Test
    fun `the helper's failures go to the given diagnostics log`() = runTest {
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, 4, "") }

        ports(HostOs.MACOS, executor) { it.startsWith("/Applications/") }.notifier
            .show(SystemNotification("Claude needs you", "api", "Open", AppRequest.openWorktree(1_000, "api", "/home/dev/projects/TASK-1"))) {}

        assertEquals(listOf(DiagnosticKind.NOTIFICATION_FAILED), log.recent(10).map { it.kind })
    }

    @Test
    fun `Linux posts with notify-send when it is on the path`() {
        assertSame(NoSystemNotifier, ports(HostOs.LINUX).notifier)
        File(bin, "notify-send").writeText("")

        assertIs<NotifySendNotifier>(ports(HostOs.LINUX).notifier)
    }

    @Test
    fun `Windows uses the tray notifier it is given`() {
        assertSame(Tray, ports(HostOs.WINDOWS).notifier)
    }

    @Test
    fun `without Herdr or Orca configured no runner notifies by itself`() = runTest {
        assertEquals(RunnerNotifications(), ports(HostOs.LINUX).runners.read())
        assertEquals(RunnerNotifications(), ports(HostOs.WINDOWS).runners.read())
    }
}

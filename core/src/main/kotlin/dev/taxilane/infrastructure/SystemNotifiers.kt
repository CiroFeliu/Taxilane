package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.io.NoSystemNotifier
import dev.taxilane.domain.io.SystemNotification
import dev.taxilane.domain.io.SystemNotifier
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.DiagnosticKind
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallationFinding
import kotlinx.coroutines.CancellationException
import java.io.File
import java.time.Instant
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

fun chooseSystemNotifier(
    os: HostOs,
    mac: () -> SystemNotifier?,
    linux: () -> SystemNotifier?,
    windows: () -> SystemNotifier?,
): SystemNotifier {
    val notifier = when (os) {
        HostOs.MACOS -> mac()
        HostOs.WINDOWS -> windows()
        HostOs.LINUX -> linux()
    }
    return notifier ?: NoSystemNotifier
}

data class NotificationHelper(val executable: String, val taxilaneApp: String?)

object NotificationHelperLocator {
    const val HELPER_BUNDLE = "Taxilane Notifications.app"
    private const val EXECUTABLE = "Contents/MacOS/taxilane-notifier"
    private const val APP_MARKER = ".app/Contents/"
    private const val RESOURCES = "Contents/app/resources"

    fun locate(resourcesDirectory: String?, javaHome: String, userHome: String, isFile: (String) -> Boolean): NotificationHelper? {
        val fromResources = resourcesDirectory?.let { directory ->
            NotificationHelper(macPath(directory, HELPER_BUNDLE, EXECUTABLE), taxilaneAppOf(directory))
        }
        val installed = listOfNotNull(taxilaneAppOf(javaHome), "/Applications/Taxilane.app", macPath(userHome, "Applications/Taxilane.app"))
            .map { app -> NotificationHelper(macPath(app, RESOURCES, HELPER_BUNDLE, EXECUTABLE), app) }
        return (listOfNotNull(fromResources) + installed).firstOrNull { isFile(it.executable) }
    }

    fun inspect(os: HostOs, helper: NotificationHelper?, isExecutable: (String) -> Boolean): InstallationFinding.NotificationHelper? = when {
        os != HostOs.MACOS -> null
        helper == null -> InstallationFinding.NotificationHelper(null, false)
        else -> InstallationFinding.NotificationHelper(helper.executable, isExecutable(helper.executable))
    }

    fun installed(os: HostOs, resourcesDirectory: String?, javaHome: String, userHome: String): InstallationFinding.NotificationHelper? =
        inspect(os, locate(resourcesDirectory, javaHome, userHome) { File(it).isFile }) { File(it).canExecute() }

    private fun macPath(base: String, vararg parts: String): String =
        (listOf(base.replace('\\', '/').trimEnd('/')) + parts).joinToString("/")

    private fun taxilaneAppOf(path: String): String? {
        val normalized = path.replace('\\', '/')
        return if (APP_MARKER in normalized) normalized.substringBefore(APP_MARKER) + ".app" else null
    }
}

class MacHelperNotifier(
    private val executor: ShellCommandExecutor,
    private val helper: NotificationHelper,
    private val requestsDirectory: String,
    private val diagnostics: DiagnosticsLog,
    private val now: () -> Instant,
) : SystemNotifier {

    override suspend fun show(notification: SystemNotification, onClick: () -> Unit) {
        val command = listOf(
            helper.executable, "post",
            "--title", notification.title,
            "--body", notification.body,
            "--request", notification.click.toJson(),
            "--requests-dir", requestsDirectory,
        ) + listOfNotNull(helper.taxilaneApp).flatMap { listOf("--app", it) } +
            listOfNotNull(notification.image).flatMap { listOf("--image", it) }
        val result = try {
            executor.executeWithin(command, POST_TIMEOUT)
        } catch (error: CommandExecutionException.TimedOut) {
            record("Notification helper didn't finish within ${error.limit}", null)
            return
        } catch (error: CommandExecutionException) {
            val reason = error.cause.message ?: error.cause::class.simpleName
            record("Notification helper couldn't be started: $reason", error.cause.stackTraceToString())
            return
        }
        if (!result.isSuccess) record(exitMessage(result.exitCode, result.stderr.trim()), null)
    }

    private fun exitMessage(code: Int, stderr: String): String {
        val meaning = EXIT_MEANINGS[code] ?: stderr.takeIf { it.isNotEmpty() }
        return "Notification helper exited with $code" + meaning?.let { ": $it" }.orEmpty()
    }

    private fun record(message: String, stackTrace: String?) {
        val last = diagnostics.recent(1).lastOrNull()
        if (last?.kind == DiagnosticKind.NOTIFICATION_FAILED && last.message == message) return
        diagnostics.record(DiagnosticEntry(now(), DiagnosticKind.NOTIFICATION_FAILED, message, stackTrace))
    }

    private companion object {
        private val POST_TIMEOUT = 30.seconds
        private val EXIT_MEANINGS = mapOf(2 to "wrong arguments", 3 to "notification permission denied", 4 to "posting failed")
    }
}

class NotifySendNotifier(
    private val executor: ShellCommandExecutor,
    private val notifySend: String,
    private val waitForClick: Boolean,
) : SystemNotifier {

    override suspend fun show(notification: SystemNotification, onClick: () -> Unit) {
        val action = if (waitForClick) listOf("--action=$CLICK_ACTION=${notification.openLabel}", "--wait") else emptyList()
        val icon = listOfNotNull(notification.image?.let { "--icon=$it" })
        val command = listOf(notifySend, "--app-name=Taxilane") + icon + action + listOf("--", notification.title, notification.body)
        val result = runQuietly { executor.executeWithin(command, if (waitForClick) WAIT_TIMEOUT else POST_TIMEOUT) } ?: return
        if (waitForClick && result.stdout.lineSequence().any { it.trim() == CLICK_ACTION }) onClick()
    }

    private companion object {
        const val CLICK_ACTION = "default"
        val POST_TIMEOUT = 10.seconds
        val WAIT_TIMEOUT = 12.hours
    }
}

private suspend fun <T> runQuietly(block: suspend () -> T): T? = try {
    block()
} catch (error: CancellationException) {
    throw error
} catch (_: Exception) {
    null
}

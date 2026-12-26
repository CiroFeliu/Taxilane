package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.io.HostEnvironment
import dev.taxilane.domain.io.LanguagePreferenceRepository
import dev.taxilane.domain.io.NotificationImages
import dev.taxilane.domain.io.NotificationPreferenceRepository
import dev.taxilane.domain.io.NotificationSetup
import dev.taxilane.domain.io.PendingNotificationStore
import dev.taxilane.domain.io.RunnerNotificationSource
import dev.taxilane.domain.io.SystemNotifier
import dev.taxilane.domain.model.Redactor
import kotlinx.coroutines.delay

class HostNotificationSetup(
    private val environment: HostEnvironment,
    private val files: TaxilaneFiles,
    private val executor: ShellCommandExecutor,
    private val process: OwnProcess = OwnProcess.current(),
) : NotificationSetup {
    override val diagnostics: DiagnosticsLog by lazy {
        val redactor = Redactor(environment.home, System.getProperty("user.name", ""), projectNames = { emptyList() }, branchNames = { emptyList() }, folders = { emptyList() })
        RotatingFileDiagnosticsLog(files.logs, redact = redactor::redact)
    }
    private val ports by lazy {
        notificationPorts(environment, files, executor, resourcesDirectory = null, javaHome = process.javaHome, waitForClick = false, windows = { null }, diagnostics = diagnostics)
    }
    private val launcher = SelfCommandLauncher(environment.os, process, { diagnostics })
    private val settings by lazy { JsonSettingsFile(files.settings) }

    override val notifier: SystemNotifier get() = ports.notifier
    override val runners: RunnerNotificationSource get() = ports.runners
    override val images: NotificationImages get() = ports.images
    override val pending: PendingNotificationStore by lazy { JsonPendingNotificationStore(files.pendingNotifications) }
    override val preferences: NotificationPreferenceRepository by lazy { JsonNotificationPreferenceRepository(settings) }
    override val language: LanguagePreferenceRepository by lazy { JsonLanguagePreferenceRepository(settings) }

    override fun startInBackground(arguments: List<String>) = launcher.startInBackground(arguments)

    override suspend fun pause(millis: Long) = delay(millis)

    override fun notificationHelper() = NotificationHelperLocator.installed(environment.os, resourcesDirectory = null, process.javaHome, environment.home)
}

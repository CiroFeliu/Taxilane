package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.io.HostEnvironment
import dev.taxilane.domain.io.NotificationImages
import dev.taxilane.domain.io.RunnerNotificationSource
import dev.taxilane.domain.io.SystemNotifier
import dev.taxilane.domain.model.HostOs
import java.io.File
import java.time.Instant

class NotificationPorts(val notifier: SystemNotifier, val runners: RunnerNotificationSource, val images: NotificationImages)

fun notificationPorts(
    environment: HostEnvironment,
    files: TaxilaneFiles,
    executor: ShellCommandExecutor,
    resourcesDirectory: String?,
    javaHome: String,
    waitForClick: Boolean,
    windows: () -> SystemNotifier?,
    diagnostics: DiagnosticsLog,
    isFile: (String) -> Boolean = { File(it).isFile },
): NotificationPorts {
    val notifier = chooseSystemNotifier(
        environment.os,
        mac = {
            NotificationHelperLocator.locate(resourcesDirectory, javaHome, environment.home, isFile)
                ?.let { MacHelperNotifier(executor, it, files.appRequests.toString(), diagnostics, Instant::now) }
        },
        linux = { ExecutableLocator(environment).find("notify-send")?.let { NotifySendNotifier(executor, it, waitForClick) } },
        windows = windows,
    )
    val herdr = HerdrConfigFile(environment::variable, environment.home, if (environment.os == HostOs.WINDOWS) "Windows" else "")
    val orca = OrcaNotificationSettings(executor, environment::variable, environment.home, environment.os)
    val images = RenderedNotificationImages(files.notificationImages)
    val herdrApp = CliHerdrAppClient(executor, { ExecutableLocator(environment).find(it) }, environment.home, environment::variable, environment.os.name)
    val herdrAppSettings = HerdrAppSettingsFile(environment::variable, environment.home)
    val runners = CachedRunnerNotifications(herdr::notifiesOnDesktop, orca::notifiedStates, herdrApp::windowRunning, herdrAppSettings::alertsOn)
    return NotificationPorts(notifier, runners, images)
}

package dev.taxilane.domain.io

import dev.taxilane.domain.model.InstallationFinding

interface NotificationSetup : BackgroundCommandLauncher {
    val notifier: SystemNotifier
    val runners: RunnerNotificationSource
    val images: NotificationImages
    val pending: PendingNotificationStore
    val preferences: NotificationPreferenceRepository
    val language: LanguagePreferenceRepository
    val diagnostics: DiagnosticsLog
    suspend fun pause(millis: Long)
    fun notificationHelper(): InstallationFinding.NotificationHelper?
}

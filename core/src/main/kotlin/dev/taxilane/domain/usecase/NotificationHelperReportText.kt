package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.InstallationFinding

internal object NotificationHelperReportText {

    fun summary(finding: InstallationFinding.NotificationHelper): String = when {
        finding.executable == null -> "Notification helper not found, so macOS notifications aren't shown"
        finding.runnable -> "Notification helper at ${finding.executable}"
        else -> "Notification helper at ${finding.executable} isn't executable, so macOS notifications aren't shown"
    }

    fun fix(finding: InstallationFinding.NotificationHelper): String =
        if (finding.executable == null) {
            "Install the Taxilane desktop app in /Applications or ~/Applications to get notifications"
        } else {
            "Run chmod +x \"${finding.executable}\", or reinstall Taxilane (brew reinstall --cask taxilane if you installed it with Homebrew)"
        }
}

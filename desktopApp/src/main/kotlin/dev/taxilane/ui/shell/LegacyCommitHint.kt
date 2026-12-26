package dev.taxilane.ui.shell

import dev.taxilane.domain.model.LegacyMigrationReport
import dev.taxilane.domain.model.printable
import dev.taxilane.ui.i18n.LegacyMigrationStrings

internal fun legacyMigrationNotes(report: LegacyMigrationReport, strings: LegacyMigrationStrings): List<String> =
    listOfNotNull(legacyCommitHint(report, strings), strings.leftoversRestart.takeIf { report.restartNeeded })

internal fun legacyCommitHint(report: LegacyMigrationReport, strings: LegacyMigrationStrings): String? {
    val changed = report.changedFiles.joinToString(", ", transform = ::printable)
    val removed = report.removedFiles.joinToString(", ", transform = ::printable)
    return when {
        changed.isEmpty() && removed.isEmpty() -> null
        removed.isEmpty() -> strings.leftoversCommitChanged(changed)
        changed.isEmpty() -> strings.leftoversCommitRemoved(removed)
        else -> strings.leftoversCommitBoth(changed, removed)
    }
}

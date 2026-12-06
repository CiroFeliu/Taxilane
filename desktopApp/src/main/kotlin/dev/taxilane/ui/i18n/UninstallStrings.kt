package dev.taxilane.ui.i18n

import dev.taxilane.domain.usecase.UninstallItemKind
import dev.taxilane.domain.usecase.UninstallOutcome

interface UninstallStrings {
    val uninstallTaxilane: String
    val uninstallDialogTitle: String
    val uninstallDialogIntro: String
    val uninstallNothingLeft: String
    fun uninstallItem(kind: UninstallItemKind, path: String): String
    fun uninstallHerdrNote(command: String): String
    val uninstallConfirm: String
    val uninstallFailedTitle: String
    fun uninstallFailure(outcome: UninstallOutcome): String
}

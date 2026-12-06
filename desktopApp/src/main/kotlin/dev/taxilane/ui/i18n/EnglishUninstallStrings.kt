package dev.taxilane.ui.i18n

import dev.taxilane.domain.usecase.UninstallItemKind
import dev.taxilane.domain.usecase.UninstallOutcome

object EnglishUninstallStrings : UninstallStrings {
    override val uninstallTaxilane = "Uninstall Taxilane…"
    override val uninstallDialogTitle = "Uninstall Taxilane"
    override val uninstallDialogIntro = "This removes what Taxilane added to this machine and quits the app. Your repositories and worktrees are kept."
    override val uninstallNothingLeft = "Taxilane left nothing else on this machine; uninstalling only quits the app."
    override fun uninstallItem(kind: UninstallItemKind, path: String) = "${label(kind)}: $path"
    override fun uninstallHerdrNote(command: String) = "Taxilane's Herdr plugin stays; remove it with: $command"
    override val uninstallConfirm = "Uninstall and quit"
    override val uninstallFailedTitle = "Some items couldn't be removed"
    override fun uninstallFailure(outcome: UninstallOutcome) = "${label(outcome.item.kind)} (${outcome.item.path}): ${outcome.error}"

    private fun label(kind: UninstallItemKind) = when (kind) {
        UninstallItemKind.CLAUDE_HOOKS -> "Claude Code hooks"
        UninstallItemKind.CODEX_GUIDE -> "Codex guide block"
        UninstallItemKind.GEMINI_GUIDE -> "Gemini guide block"
        UninstallItemKind.GRADLE_INIT_SCRIPT -> "Gradle init script"
        UninstallItemKind.COMMAND_LINE_TOOL -> "Command-line launcher"
        UninstallItemKind.TAXILANE_FOLDER -> "Taxilane folder"
    }
}

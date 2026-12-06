package dev.taxilane.ui.i18n

import dev.taxilane.domain.usecase.UninstallItemKind
import dev.taxilane.domain.usecase.UninstallOutcome

object SpanishUninstallStrings : UninstallStrings {
    override val uninstallTaxilane = "Desinstalar Taxilane…"
    override val uninstallDialogTitle = "Desinstalar Taxilane"
    override val uninstallDialogIntro = "Esto quita lo que Taxilane añadió a esta máquina y cierra la app. Tus repositorios y worktrees se conservan."
    override val uninstallNothingLeft = "Taxilane no dejó nada más en esta máquina; desinstalar solo cierra la app."
    override fun uninstallItem(kind: UninstallItemKind, path: String) = "${label(kind)}: $path"
    override fun uninstallHerdrNote(command: String) = "El plugin de Taxilane para Herdr se queda; quítalo con: $command"
    override val uninstallConfirm = "Desinstalar y cerrar"
    override val uninstallFailedTitle = "No se han podido quitar algunos elementos"
    override fun uninstallFailure(outcome: UninstallOutcome) = "${label(outcome.item.kind)} (${outcome.item.path}): ${outcome.error}"

    private fun label(kind: UninstallItemKind) = when (kind) {
        UninstallItemKind.CLAUDE_HOOKS -> "Hooks de Claude Code"
        UninstallItemKind.CODEX_GUIDE -> "Bloque de la guía de Codex"
        UninstallItemKind.GEMINI_GUIDE -> "Bloque de la guía de Gemini"
        UninstallItemKind.GRADLE_INIT_SCRIPT -> "Script de init de Gradle"
        UninstallItemKind.COMMAND_LINE_TOOL -> "Lanzador de la línea de comandos"
        UninstallItemKind.TAXILANE_FOLDER -> "Carpeta de Taxilane"
    }
}

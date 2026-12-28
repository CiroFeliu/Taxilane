package dev.taxilane.ui.i18n

import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.OverlapSkipReason

object SpanishOverlapStrings : OverlapStrings {
    override fun markLabel(files: Int, worktree: String?, worktrees: Int, conflicts: Int, unknown: Int) = listOfNotNull(
        "${if (files == 1) "1 archivo cambiado" else "$files archivos cambiados"} también en ${worktree ?: "otros $worktrees worktrees"}",
        (if (conflicts == 1) "1 daría conflicto" else "$conflicts darían conflicto").takeIf { conflicts > 0 },
        (if (unknown == 1) "no se sabe si 1 daría conflicto" else "no se sabe si $unknown darían conflicto").takeIf { unknown > 0 },
    ).joinToString(" · ")

    override fun fileCount(count: Int) = if (count == 1) "1 archivo compartido" else "$count archivos compartidos"
    override fun alsoChangedIn(worktree: String) = "También cambiados en $worktree"
    override val wouldConflict = "Daría conflicto"
    override fun cantTell(reason: MergeForecast.Unknown) = "No se sabe si daría conflicto: ${explained(reason)}"
    override fun moreFiles(count: Int) = "$count más; `taxilane overlap` los lista todos"
    override fun unreadable(reason: String) = "No se ha podido comprobar si comparte archivos con otros worktrees: $reason"
    override fun notCompared(reason: OverlapSkipReason, detail: String?) =
        "Sin comparar con otros worktrees: ${listOfNotNull(explained(reason), detail).joinToString(": ")}"

    private fun explained(reason: MergeForecast.Unknown) = when (reason) {
        is MergeForecast.GitTooOld -> "hace falta Git ${reason.minimum} o posterior"
        is MergeForecast.MergeDriver -> "lo decide el merge driver ${reason.name}"
        MergeForecast.MovedOnOneSide -> "uno de los worktrees lo ha movido o borrado"
        is MergeForecast.Failed -> reason.detail
    }

    private fun explained(reason: OverlapSkipReason) = when (reason) {
        OverlapSkipReason.PRUNABLE -> "falta su carpeta"
        OverlapSkipReason.NO_BASE -> "no tiene base"
        OverlapSkipReason.READ_FAILED -> "no se han podido leer sus cambios"
    }
}

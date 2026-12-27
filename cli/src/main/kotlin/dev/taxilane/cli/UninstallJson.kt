package dev.taxilane.cli

import dev.taxilane.domain.usecase.UninstallItemKind
import dev.taxilane.domain.usecase.UninstallOutcome
import dev.taxilane.domain.usecase.UninstallPreview
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

internal const val UNINSTALL_APP_OPEN =
    "taxilane: the Taxilane app is open; quit it first, or use \"Uninstall Taxilane…\" in its preferences"
internal const val UNINSTALL_NOTHING_LEFT = "Nothing to remove: Taxilane left nothing on this machine."
internal const val UNINSTALL_NOTHING_REMOVED = "Nothing removed."
internal const val UNINSTALL_QUESTION = "Remove them? [y/N] "

internal fun uninstallLabel(kind: UninstallItemKind): String = when (kind) {
    UninstallItemKind.CLAUDE_HOOKS -> "Claude Code hooks"
    UninstallItemKind.CODEX_GUIDE -> "Codex guide block"
    UninstallItemKind.GEMINI_GUIDE -> "Gemini guide block"
    UninstallItemKind.GRADLE_INIT_SCRIPT -> "Gradle init script"
    UninstallItemKind.COMMAND_LINE_TOOL -> "command-line launcher"
    UninstallItemKind.TAXILANE_FOLDER -> "Taxilane folder"
}

internal fun uninstallPreviewLines(preview: UninstallPreview): List<String> =
    listOf("This removes what Taxilane added to this machine:") + preview.items.flatMap { item ->
        listOfNotNull("  - ${uninstallLabel(item.kind)}  ${item.path}", item.problem?.let { "    it can't be removed: ${it.message}" })
    }

internal fun uninstallOutcomeLine(outcome: UninstallOutcome): String {
    val label = uninstallLabel(outcome.item.kind)
    return if (outcome.removed) "Removed $label" else "taxilane: couldn't remove $label (${outcome.item.path}): ${outcome.error}"
}

internal fun uninstallNotes(preview: UninstallPreview): List<String> = listOfNotNull(
    preview.herdrRemoval?.let { "Taxilane's Herdr plugin stays; remove it with: ${it.joinToString(" ")}" },
)

internal fun uninstallJson(preview: UninstallPreview, outcomes: List<UninstallOutcome>?): JsonObject = buildJsonObject {
    put("applied", outcomes != null)
    putJsonArray("items") {
        (outcomes ?: preview.items.map { UninstallOutcome(it, it.problem?.message) }).forEach { outcome ->
            addJsonObject {
                put("kind", outcome.item.kind.id)
                put("path", outcome.item.path)
                put("outcome", outcomeName(outcome, applied = outcomes != null))
                outcome.error?.let { put("error", it) }
            }
        }
    }
    putJsonArray("notes") { uninstallNotes(preview).forEach { add(it) } }
}

private fun outcomeName(outcome: UninstallOutcome, applied: Boolean): String = when {
    !applied -> "pending"
    outcome.removed -> "removed"
    else -> "failed"
}

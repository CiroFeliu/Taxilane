package dev.taxilane.cli

import dev.taxilane.cli.TaxilaneCli.Companion.EXIT_OK
import dev.taxilane.domain.model.KnownMultirepos
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoUnavailability
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.UnavailableMultirepo
import dev.taxilane.domain.model.printable
import dev.taxilane.engine.TaxilaneEngine
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

internal class MultirepoListCommand(
    private val engine: TaxilaneEngine,
    private val sameDirectory: (String, String) -> Boolean,
    private val out: (String) -> Unit,
) {

    suspend fun run(json: Boolean): Int {
        val known = engine.resolveMultirepo.validatedListing()
        val projects = engine.ports.projectRepository.list()
        val projectOf = { path: String -> projects.firstOrNull { sameDirectory(it.config.baseRepositoryPath, path) } }
        if (json) out(multirepoListJson(known, projectOf).compact()) else textLines(known, projectOf).forEach(out)
        return EXIT_OK
    }

    private fun textLines(known: KnownMultirepos, projectOf: (String) -> Project?): List<String> {
        val lines = known.available.flatMap { multirepo -> multirepoLines(multirepo, projectOf) } +
            known.unavailable.map { printable("${it.folder}  unavailable: ${it.reason.label}" + it.reason.detail?.let { detail -> " ($detail)" }.orEmpty()) }
        return lines.ifEmpty { listOf("no multirepos") }
    }

    private fun multirepoLines(multirepo: Multirepo, projectOf: (String) -> Project?): List<String> =
        listOf(printable("${multirepo.name}  ${multirepo.folder}") + if (multirepo.approved) "" else "  not approved") +
            multirepo.repositories.map { repository ->
                val project = projectOf(repository.path)
                printable("  ${repository.alias}  ${repository.path}  " + if (project == null) "no-project" else "project=${project.name}")
            }
}

internal fun multirepoListJson(known: KnownMultirepos, projectOf: (String) -> Project?): JsonObject = buildJsonObject {
    putJsonArray("multirepos") {
        known.available.forEach { multirepo ->
            addJsonObject {
                put("name", multirepo.name)
                put("path", multirepo.folder)
                put("approved", multirepo.approved)
                putJsonArray("repos") {
                    multirepo.repositories.forEach { repository ->
                        addJsonObject {
                            put("alias", repository.alias)
                            put("path", repository.path)
                            put("project", projectOf(repository.path)?.id)
                        }
                    }
                }
            }
        }
    }
    putJsonArray("unavailable") { known.unavailable.forEach { addJsonObject { unavailableEntry(it) } } }
}

private fun JsonObjectBuilder.unavailableEntry(multirepo: UnavailableMultirepo) {
    put("path", multirepo.folder)
    put("reason", multirepo.reason.label)
    put("detail", multirepo.reason.detail)
}

internal val MultirepoUnavailability.label: String
    get() = when (this) {
        MultirepoUnavailability.FolderUnreachable -> "folder-unreachable"
        MultirepoUnavailability.DeclarationMissing -> "declaration-missing"
        is MultirepoUnavailability.InvalidDeclaration -> "invalid-declaration"
    }

internal val MultirepoUnavailability.detail: String?
    get() = (this as? MultirepoUnavailability.InvalidDeclaration)?.detail

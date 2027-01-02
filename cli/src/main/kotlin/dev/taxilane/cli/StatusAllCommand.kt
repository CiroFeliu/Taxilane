package dev.taxilane.cli

import dev.taxilane.domain.model.Project
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class StatusAllCommand(
    private val reader: RepositoryStatusReader,
    private val listProjects: () -> List<Project>,
    private val out: Appendable,
    private val err: Appendable,
) {
    suspend fun run(json: Boolean): Int {
        val projects = listProjects()
        val reads = coroutineScope {
            reader.readAll(projects.map { it.config }, async { reader.readMachine(projects.map { it.config.baseRepositoryPath }) }, Semaphore(RepositoryStatusReader.MAX_CONCURRENT_STATUS_READS))
        }
        when {
            json -> out.append(statusAllJson(projects.zip(reads)).compact()).append('\n')
            projects.isEmpty() -> out.append("No projects registered.\n")
            else -> out.append(projects.zip(reads).joinToString("\n") { (project, read) -> projectLines(project, read) })
        }
        noteUncheckedAgents(err, reads.firstNotNullOfOrNull { it.getOrNull()?.agentsProblem })
        return TaxilaneCli.EXIT_OK
    }

    private fun projectLines(project: Project, read: Result<RepositoryStatus>): String = buildString {
        append("${project.name}  ${project.config.baseRepositoryPath}\n")
        read.fold(
            onSuccess = { status -> status.entries.forEach { append(statusLine(it)).append('\n') } },
            onFailure = { append("error: ${failureReason(it)}\n") },
        )
    }
}

internal fun statusAllJson(reads: List<Pair<Project, Result<RepositoryStatus>>>): JsonObject = buildJsonObject {
    put("projects", buildJsonArray { reads.forEach { (project, read) -> add(projectStatusJson(project, read)) } })
}

internal fun projectStatusJson(project: Project, read: Result<RepositoryStatus>): JsonObject = buildJsonObject {
    val status = read.getOrNull() ?: RepositoryStatus(project.config.baseRepositoryPath, null, emptyList())
    put("name", project.name)
    put("id", project.id)
    statusJson(status.repository, status.mainBranch, status.entries, status.agentsProblem).forEach { (key, value) -> put(key, value) }
    put("error", read.exceptionOrNull()?.let(::failureReason))
}

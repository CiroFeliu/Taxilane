package dev.taxilane.cli

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import kotlinx.coroutines.delay
import kotlin.time.TimeSource

internal class StatusFeed(
    private val reader: RepositoryStatusReader,
    private val fileManager: FileManager,
    private val listProjects: () -> List<Project>,
    private val configFor: suspend (String) -> ProjectConfig,
    private val out: Appendable,
    private val err: Appendable,
) {
    suspend fun run(command: CliCommand.Status, directory: String): Int = when {
        command.watch -> StatusWatchCommand(reader, fileManager, WatchOutput(out, ::delay), TimeSource.Monotonic).run(watched(command.all, directory), command.intervalSeconds)
        command.all -> StatusAllCommand(reader, listProjects, out, err).run(command.json)
        else -> printOne(command.json, reader.read(directory))
    }

    private suspend fun watched(all: Boolean, directory: String): List<WatchedRepository> =
        if (all) listProjects().map { WatchedRepository(it, it.config) } else listOf(WatchedRepository(null, configFor(directory)))

    private fun printOne(json: Boolean, status: RepositoryStatus): Int {
        if (json) {
            out.append(statusJson(status.repository, status.mainBranch, status.entries, status.agentsProblem).compact()).append('\n')
        } else {
            status.entries.forEach { out.append(statusLine(it)).append('\n') }
        }
        noteUncheckedAgents(err, status.agentsProblem)
        return TaxilaneCli.EXIT_OK
    }
}

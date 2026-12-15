package dev.taxilane.cli

import dev.taxilane.domain.model.IOS_SIMULATOR_KEY
import dev.taxilane.domain.model.IOS_SIMULATOR_UDID
import dev.taxilane.domain.model.LiveEnvironmentFile
import dev.taxilane.domain.model.SessionEnvironment
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeEnvironment
import dev.taxilane.domain.usecase.EnvironmentFormat
import dev.taxilane.domain.usecase.formatEnvironment
import dev.taxilane.engine.TaxilaneEngine
import java.io.File
import java.io.FileNotFoundException
import java.time.Instant

internal class SessionEnvironmentHook(
    private val engine: TaxilaneEngine,
    private val environmentFile: () -> String?,
    private val worktreeContaining: suspend (String) -> Pair<String, Worktree>,
    private val now: () -> Instant,
    private val watchedFiles: (admin: String) -> List<String>,
) {
    private val fileManager = engine.ports.fileManager

    suspend fun deliver(repository: String, worktreePath: String, environment: WorktreeEnvironment) {
        val path = environmentFile()?.takeIf { it.isNotBlank() } ?: return
        val names = acquisitionNames(repository)
        val fixed = formatEnvironment(environment.copy(variables = environment.variables.filterNot { it.first in names }), EnvironmentFormat.SH)
        val live = if (names.isEmpty()) "" else liveLine(worktreePath)
        if (fixed.isNotEmpty() || live.isNotEmpty()) append(path, fixed + live)
    }

    suspend fun refresh(path: String): Int {
        val startedAt = now().toEpochMilli()
        val (repository, worktree) = worktreeContaining(path)
        val admin = engine.resolveEnvironment.directoriesOf(worktree.path).admin
        val watched = watchedFiles(admin).associateWith(fileManager::exists)
        val environment = engine.resolveEnvironment(repository, worktree.path, reserve = false).getOrThrow()
        val live = liveFile(admin, worktree.path)
        fileManager.writeText(live.path, SessionEnvironment.liveFile(live, watched, acquisitionNames(repository), existing(environment)))
        fileManager.setLastModifiedMillis(live.path, SessionEnvironment.stampBefore(startedAt))
        return EXIT_OK
    }

    private suspend fun existing(environment: WorktreeEnvironment): List<Pair<String, String>> {
        val recorded = environment.resources[IOS_SIMULATOR_KEY] ?: return environment.variables
        val provided = IOS_SIMULATOR_UDID to recorded
        val gone = provided in environment.variables && engine.ports.appleSimulators.devices().none { it.udid == recorded }
        return if (gone) environment.variables - provided else environment.variables
    }

    private fun acquisitionNames(repository: String): Set<String> =
        SessionEnvironment.acquisitionNames(engine.ports.provisioningSource.read(repository), engine.ports.appleSimulators.isSupported())

    private suspend fun liveLine(worktreePath: String): String {
        val live = liveFile(engine.resolveEnvironment.directoriesOf(worktreePath).admin, worktreePath)
        fileManager.deleteFile(live.path)
        return SessionEnvironment.refreshLine(live)
    }

    private fun liveFile(admin: String, worktreePath: String) =
        LiveEnvironmentFile(File(admin, SessionEnvironment.FILE_NAME).path, worktreePath, COMMAND)

    private fun append(path: String, content: String) {
        try {
            File(path).appendText(content)
        } catch (error: FileNotFoundException) {
            throw FileNotFoundException("$path (can't be written)").also { it.initCause(error) }
        }
    }

    private companion object {
        const val COMMAND = "taxilane"
        const val EXIT_OK = 0
    }
}

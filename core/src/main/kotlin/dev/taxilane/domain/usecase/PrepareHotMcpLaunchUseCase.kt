package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.HotMcpLaunchReader
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.model.HotMcpLaunch
import dev.taxilane.domain.model.HotMcpLaunchFailure
import dev.taxilane.domain.model.HotMcpLaunchProblem
import dev.taxilane.domain.model.PreparedHotMcpLaunch
import dev.taxilane.domain.model.hotMcpArgumentFile
import dev.taxilane.domain.model.hotMcpLaunchDirectory
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.serialization.json.Json

class PrepareHotMcpLaunchUseCase(
    private val provisioningSource: RepositoryProvisioningSource,
    private val reader: HotMcpLaunchReader,
    private val fileManager: FileManager,
    private val pathSeparator: String,
) {
    suspend operator fun invoke(worktreePath: String, module: String?): Result<PreparedHotMcpLaunch> = runSuspendCatching {
        val target = module ?: runSuspendCatching { provisioningSource.read(worktreePath).providers.desktopApp?.module }.getOrNull()
            ?: throw HotMcpLaunchFailure(HotMcpLaunchProblem.ModuleRequired)
        val projectPath = ":" + target.trimStart(':')
        val directory = hotMcpLaunchDirectory(worktreePath, projectPath)
        val launchFile = "$directory/$LAUNCH_FILE"
        val argumentFile = "$directory/$ARGUMENT_FILE"
        val launch = keptLaunch(launchFile, argumentFile) ?: freshLaunch(worktreePath, projectPath, launchFile, argumentFile)
        PreparedHotMcpLaunch(launch.javaExecutable, argumentFile)
    }

    private fun keptLaunch(launchFile: String, argumentFile: String): HotMcpLaunch? {
        val kept = fileManager.lastModifiedMillis(launchFile)?.takeIf { fileManager.exists(argumentFile) }?.let { keptAt ->
            decodedOrNull(fileManager.readText(launchFile).orEmpty())?.let { keptAt to it }
        }
        return kept?.takeUnless { (keptAt, launch) -> isStale(launch, keptAt) }?.second
    }

    private fun isStale(launch: HotMcpLaunch, keptAt: Long): Boolean =
        launch.buildFiles.any { (fileManager.lastModifiedMillis(it) ?: Long.MAX_VALUE) > keptAt } ||
            (launch.classpath + launch.javaExecutable).any { !fileManager.exists(it) }

    private suspend fun freshLaunch(worktreePath: String, module: String, launchFile: String, argumentFile: String): HotMcpLaunch {
        reader.read(worktreePath, module, launchFile)
        val text = fileManager.readText(launchFile)
            ?: throw HotMcpLaunchFailure(HotMcpLaunchProblem.Unreadable(module, "Gradle wrote no launch"))
        val launch = decoded(module, text)
        fileManager.writeText(argumentFile, hotMcpArgumentFile(launch, pathSeparator))
        return launch
    }

    private fun decoded(module: String, text: String): HotMcpLaunch {
        val launch = runSuspendCatching { LAUNCH_JSON.decodeFromString<HotMcpLaunch>(text) }.getOrElse { error ->
            throw HotMcpLaunchFailure(HotMcpLaunchProblem.Unreadable(module, error.toString().substringAfter(": ").lineSequence().first()))
        }
        if (!launch.isComplete) throw HotMcpLaunchFailure(HotMcpLaunchProblem.Unreadable(module, "it names no Java executable, classpath or main class"))
        return launch
    }

    private val HotMcpLaunch.isComplete: Boolean
        get() = classpath.isNotEmpty() && mainClass.isNotBlank() && javaExecutable.isNotBlank()

    private fun decodedOrNull(text: String): HotMcpLaunch? =
        runSuspendCatching { LAUNCH_JSON.decodeFromString<HotMcpLaunch>(text) }.getOrNull()

    private companion object {
        const val LAUNCH_FILE = "launch.json"
        const val ARGUMENT_FILE = "server.argfile"
    }
}

private val LAUNCH_JSON = Json { ignoreUnknownKeys = true }

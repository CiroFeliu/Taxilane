package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.HotMcpLaunchReader
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.model.HotMcpLaunch
import dev.taxilane.domain.model.HotMcpLaunchFailure
import dev.taxilane.domain.model.HotMcpLaunchProblem
import dev.taxilane.domain.model.KeptHotMcpLaunch
import dev.taxilane.domain.model.PreparedHotMcpLaunch
import dev.taxilane.domain.model.hotMcpArgumentFile
import dev.taxilane.domain.model.hotMcpLaunchDirectory
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.serialization.json.Json
import java.util.UUID

class PrepareHotMcpLaunchUseCase(
    private val provisioningSource: RepositoryProvisioningSource,
    private val reader: HotMcpLaunchReader,
    private val fileManager: FileManager,
    private val pathSeparator: String,
) {
    private val fingerprint = HotMcpLaunchFingerprint(fileManager)

    suspend operator fun invoke(worktreePath: String, module: String?): Result<PreparedHotMcpLaunch> = runSuspendCatching {
        val target = module ?: runSuspendCatching { provisioningSource.read(worktreePath).providers.desktopApp?.module }.getOrNull()
            ?: throw HotMcpLaunchFailure(HotMcpLaunchProblem.ModuleRequired)
        val projectPath = ":" + target.trimStart(':')
        val directory = hotMcpLaunchDirectory(worktreePath, projectPath)
        val launchFile = "$directory/$LAUNCH_FILE"
        val argumentFile = "$directory/$ARGUMENT_FILE"
        val launch = keptLaunch(launchFile) ?: freshLaunch(worktreePath, projectPath, launchFile)
        writeArgumentFile(argumentFile, launch)
        PreparedHotMcpLaunch(launch.javaExecutable, argumentFile)
    }

    private fun keptLaunch(launchFile: String): HotMcpLaunch? =
        fileManager.readText(launchFile)?.let(::keptOrNull)?.takeIf(::isCurrent)?.launch

    private fun isCurrent(kept: KeptHotMcpLaunch): Boolean =
        kept.fingerprint == fingerprint.of(reader.fingerprint, kept.launch) &&
            (kept.launch.classpath + kept.launch.javaExecutable).all(fileManager::exists)

    private suspend fun freshLaunch(worktreePath: String, module: String, launchFile: String): HotMcpLaunch {
        val launch = decoded(module, textReadThroughGradle(worktreePath, module, "$launchFile.${UUID.randomUUID()}"))
        val kept = KeptHotMcpLaunch(fingerprint.of(reader.fingerprint, launch), launch)
        fileManager.writeText(launchFile, LAUNCH_JSON.encodeToString(kept))
        return launch
    }

    private suspend fun textReadThroughGradle(worktreePath: String, module: String, outputFile: String): String =
        try {
            reader.read(worktreePath, module, outputFile)
            fileManager.readText(outputFile) ?: throw HotMcpLaunchFailure(HotMcpLaunchProblem.Unreadable(module, "Gradle wrote no launch"))
        } finally {
            fileManager.deleteFile(outputFile)
        }

    private fun writeArgumentFile(argumentFile: String, launch: HotMcpLaunch) {
        val text = hotMcpArgumentFile(launch, pathSeparator)
        if (fileManager.readText(argumentFile) != text) fileManager.writeText(argumentFile, text)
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

    private fun keptOrNull(text: String): KeptHotMcpLaunch? =
        runSuspendCatching { LAUNCH_JSON.decodeFromString<KeptHotMcpLaunch>(text) }.getOrNull()

    private companion object {
        const val LAUNCH_FILE = "launch.json"
        const val ARGUMENT_FILE = "server.argfile"
    }
}

private val LAUNCH_JSON = Json { ignoreUnknownKeys = true }

package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.KmpTestWiring
import dev.taxilane.domain.model.HooksInstallState
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyMigrationFailure
import dev.taxilane.domain.model.LegacyMigrationReport
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.RepositoryFile
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.UserFile
import dev.taxilane.domain.model.MULTIREPO_FILE_NAME
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.runSuspendCatching
import java.io.IOException

class LegacyMigrationSteps(
    val moveUserFolder: () -> Result<UserFolderMigration>,
    val replaceHerdrPlugin: suspend () -> Result<Boolean>,
    val replaceLauncher: suspend () -> Result<CommandLineToolInstallation>,
    val moveToTrash: (String) -> Unit,
    val registeredRepositories: () -> List<String>,
    val knownMultirepoFolders: () -> List<String>,
    val legacyAppRunning: () -> Boolean,
)

class MigrateLegacyLeftoversUseCase(
    private val detect: DetectLegacyLeftoversUseCase,
    private val fileManager: FileManager,
    private val hooks: ClaudeCodeHooks,
    private val kmpTestWiring: KmpTestWiring,
    private val steps: LegacyMigrationSteps,
) {

    suspend operator fun invoke(workingDirectory: String): LegacyMigrationReport {
        val outcome = clean(detect.full(workingDirectory), updateHooks = true)
        updateRenamedUserHooks()
        return outcome.report(detect.full(workingDirectory), otherProjects(workingDirectory))
    }

    suspend fun leftoversOfMachine(home: String): List<LegacyLeftover> =
        (detect.full(home) + registeredRepositoryLeftovers() + knownMultirepoDeclarations()).distinct()

    suspend fun migrateMachine(home: String): LegacyMigrationReport {
        val outcome = clean(leftoversOfMachine(home), updateHooks = true)
        updateRenamedUserHooks()
        return outcome.report(leftoversOfMachine(home), emptyList())
    }

    private fun updateRenamedUserHooks() {
        val settings = detect.userSettings
        if (hooks.status(settings).getOrNull()?.state == HooksInstallState.OUTDATED) hooks.install(UserFile(settings))
    }

    private suspend fun registeredRepositoryLeftovers(): List<LegacyLeftover> = registeredRepositories().flatMap { repository ->
        val config = joinPath(repository, LegacyNames.REPOSITORY_CONFIG)
        val settings = ClaudeCodeHooks.projectSettings(repository)
        listOfNotNull(
            LegacyLeftover.RepositoryConfig(config).takeIf { fileManager.exists(config) },
            LegacyLeftover.Hooks(settings).takeIf { hooks.hasLegacyHooks(settings.path) },
        )
    }

    private suspend fun knownMultirepoDeclarations(): List<LegacyLeftover> =
        runSuspendCatching { steps.knownMultirepoFolders() }.getOrDefault(emptyList())
            .map { joinPath(it, LegacyNames.MULTIREPO_DECLARATION) }
            .filter(fileManager::exists)
            .map { LegacyLeftover.MultirepoDeclaration(it) }

    private suspend fun registeredRepositories(): List<String> = runSuspendCatching { steps.registeredRepositories() }.getOrDefault(emptyList())

    suspend fun replaceUserIntegrations(): List<LegacyMigrationFailure> = clean(detect.userIntegrations(), updateHooks = false).failed

    private suspend fun clean(leftovers: List<LegacyLeftover>, updateHooks: Boolean): MigrationOutcome {
        val outcome = MigrationOutcome()
        leftovers.forEach { leftover ->
            val action = cleanup(leftover, updateHooks, outcome) ?: return@forEach
            runSuspendCatching { action() }
                .onSuccess { outcome.cleaned += leftover }
                .onFailure { outcome.failed += LegacyMigrationFailure(leftover, it.message ?: it.javaClass.simpleName) }
        }
        return outcome
    }

    private fun cleanup(leftover: LegacyLeftover, updateHooks: Boolean, outcome: MigrationOutcome): (suspend () -> Unit)? = when (leftover) {
        is LegacyLeftover.UserFolder -> {
            { if (leftover.alongsideCurrent) deleteLegacyUserFolder(leftover.path) else steps.moveUserFolder().getOrThrow() }
        }
        is LegacyLeftover.RepositoryConfig -> {
            { rename(leftover.path, LegacyNames.REPOSITORY_CONFIG, RepositoryProvisioning.CONFIG_FILE_NAME, outcome) }
        }
        is LegacyLeftover.MultirepoDeclaration -> {
            { rename(leftover.path, LegacyNames.MULTIREPO_DECLARATION, MULTIREPO_FILE_NAME, outcome) }
        }
        is LegacyLeftover.Hooks -> {
            { replaceHooks(leftover, updateHooks, outcome) }
        }
        is LegacyLeftover.InitScript -> {
            { replaceInitScript(leftover.path) }
        }
        is LegacyLeftover.Launcher -> {
            { outcome.restartNeeded = steps.replaceLauncher().getOrThrow().restartNeeded }
        }
        LegacyLeftover.HerdrPlugin -> {
            { steps.replaceHerdrPlugin().getOrThrow() }
        }
        is LegacyLeftover.MacApp -> {
            { steps.moveToTrash(leftover.path) }
        }
        is LegacyLeftover.Package -> null
    }

    private fun deleteLegacyUserFolder(path: String) {
        if (steps.legacyAppRunning()) throw UserFolderMigrationError.LegacyAppRunning(path)
        fileManager.deleteRecursively(path)
    }

    private fun replaceHooks(leftover: LegacyLeftover.Hooks, updateHooks: Boolean, outcome: MigrationOutcome) {
        if (hooks.replaceLegacy(leftover.settings).getOrThrow()) outcome.writtenSettings += leftover.settingsPath
        listIfWritten(leftover, outcome)
        if (updateHooks && !hooks.install(leftover.settings).getOrThrow().isEmpty) {
            outcome.writtenSettings += leftover.settingsPath
            listIfWritten(leftover, outcome)
        }
    }

    private fun listIfWritten(leftover: LegacyLeftover.Hooks, outcome: MigrationOutcome) {
        val settings = leftover.settings as? RepositoryFile ?: return
        val changed = hooks.changedPath(settings)?.takeIf { settings.path in outcome.writtenSettings } ?: return
        if (changed !in outcome.changed) outcome.changed += changed
    }

    private fun rename(legacyPath: String, legacyName: String, newName: String, outcome: MigrationOutcome) {
        val target = legacyPath.removeSuffix(legacyName) + newName
        if (!fileManager.exists(target)) {
            fileManager.writeText(target, fileManager.readText(legacyPath) ?: throw IOException("Could not read $legacyPath"))
            outcome.changed += target
        }
        fileManager.deleteFile(legacyPath)
        outcome.removed += legacyPath
    }

    private fun replaceInitScript(path: String) {
        fileManager.deleteFile(path)
        if (path.endsWith(LegacyNames.IOS_SIMULATOR_INIT_SCRIPT)) kmpTestWiring.installInitScript()
    }

    private suspend fun otherProjects(workingDirectory: String): List<String> =
        registeredRepositories()
            .filterNot { workingDirectory == it || workingDirectory.startsWith("$it/") }
            .filter { fileManager.exists(joinPath(it, LegacyNames.REPOSITORY_CONFIG)) }
}

private class MigrationOutcome {
    val cleaned = mutableListOf<LegacyLeftover>()
    val changed = mutableListOf<String>()
    val removed = mutableListOf<String>()
    val failed = mutableListOf<LegacyMigrationFailure>()
    var restartNeeded = false
    val writtenSettings = mutableSetOf<String>()

    fun report(remaining: List<LegacyLeftover>, otherProjects: List<String>) =
        LegacyMigrationReport(cleaned, failed, remaining, otherProjects, changed, removed, restartNeeded)
}

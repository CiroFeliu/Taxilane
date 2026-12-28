package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.AndroidSdk
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.model.AvdFailure
import dev.taxilane.domain.model.AvdProblem
import dev.taxilane.domain.model.EMULATOR_PORT_KEY
import dev.taxilane.domain.model.OwnedAvd
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeEnvironment
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.canonicalKey
import dev.taxilane.domain.model.canonicalPath
import dev.taxilane.domain.model.emulatorSerial
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.model.sameDirectory

data class RunningOrphans(val abandoned: Map<String, String> = emptyMap(), val inUse: Map<String, String> = emptyMap())

class WorktreeLookup(
    val worktrees: suspend (ProjectConfig) -> Result<List<Worktree>>,
    val environment: suspend (ProjectConfig, Worktree) -> Result<WorktreeEnvironment>,
    val projects: () -> List<ProjectConfig>,
)

class DeleteOrphanedAvdsUseCase(
    private val provisioningSource: RepositoryProvisioningSource,
    private val sdk: AndroidSdk,
    private val fileManager: FileManager,
    private val shutDown: EmulatorShutdown,
    private val lookup: WorktreeLookup,
) {

    suspend fun orphans(config: ProjectConfig): Result<List<OwnedAvd>> = runSuspendCatching {
        if (provisioningSource.read(config.baseRepositoryPath).providers.emulator == null) return@runSuspendCatching emptyList()
        val missing = sdk.ownedAvds(config.baseRepositoryPath, worktreeFolders(config)).filterNot { fileManager.exists(it.worktreePath) }
        if (missing.isEmpty()) return@runSuspendCatching emptyList()
        val listed = lookup.worktrees(config).getOrThrow().map { canonicalKey(it.path) }
        missing.filter { canonicalKey(it.worktreePath) !in listed }
    }

    suspend fun running(config: ProjectConfig, orphans: List<OwnedAvd>): Result<RunningOrphans> = runSuspendCatching {
        if (orphans.isEmpty()) return@runSuspendCatching RunningOrphans()
        val names = orphans.map { it.name }.toSet()
        val running = avdBySerial(config).filterValues { it in names }
        if (running.isEmpty()) return@runSuspendCatching RunningOrphans()
        val reserved = reservedSerials(config)
        RunningOrphans(abandoned = running.filterKeys { it !in reserved }, inUse = running.filterKeys { it in reserved })
    }

    suspend operator fun invoke(config: ProjectConfig, chosen: (OwnedAvd) -> Boolean): AvdDeletion =
        runSuspendCatching {
            val orphans = orphans(config).getOrThrow().filter(chosen)
            val running = running(config, orphans).getOrThrow()
            val kept = running.inUse.map { (serial, avd) -> AvdFailure(AvdProblem.StillInUse(avd, serial)) }
            orphans.map { it.name }.filterNot { it in running.inUse.values }
                .map { name -> delete(config, name, running.abandoned.filterValues { it == name }.keys) }
                .total() + AvdDeletion(failures = kept)
        }.getOrElse { error ->
            AvdDeletion(failures = listOf(error as? WorktreeError ?: AvdFailure(AvdProblem.ListFailed(config.baseRepositoryPath, error.toString()))))
        }

    private suspend fun delete(config: ProjectConfig, name: String, serials: Set<String>): AvdDeletion {
        val exits = serials.associateWith { shutDown(config, it) }
        val stopped = AvdDeletion(stoppedEmulators = exits.filterValues { it == EmulatorExit.Stopped }.keys.toList())
        val failures = exits.values.filterIsInstance<EmulatorExit.Failed>().map { it.error }
        return stopped + if (failures.isEmpty()) sdk.tryDelete(name) else AvdDeletion(failures = failures)
    }

    private suspend fun avdBySerial(config: ProjectConfig): Map<String, String> {
        val location = sdk.locate(config.baseRepositoryPath)
        return sdk.attachedDevices(location).keys.filter { it.startsWith("emulator-") }.associateWith { serial ->
            sdk.runningAvd(location, serial) ?: throw AvdFailure(AvdProblem.EmulatorUnidentified(serial))
        }
    }

    private suspend fun reservedSerials(config: ProjectConfig): Set<String> =
        lookup.worktrees(config).getOrThrow().filterNot { it.isPrunable }
            .mapNotNull { lookup.environment(config, it).getOrThrow().ports[EMULATOR_PORT_KEY]?.let(::emulatorSerial) }
            .toSet()

    private fun worktreeFolders(config: ProjectConfig): List<String> {
        val shared = lookup.projects().filterNot { sameDirectory(it.baseRepositoryPath, config.baseRepositoryPath) }.map { canonicalKey(it.worktreesRoot) }
        return listOf(config.worktreesRoot, joinPath(config.baseRepositoryPath, CLAUDE_CODE_FOLDER))
            .filter { it.isNotBlank() && canonicalKey(it) !in shared }
            .flatMap { listOf(it, canonicalPath(it)) }
            .distinct()
    }

    private companion object {
        const val CLAUDE_CODE_FOLDER = ".claude/worktrees"
    }
}

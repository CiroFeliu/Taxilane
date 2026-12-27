package dev.taxilane.ui.machine

import dev.taxilane.domain.model.ComposeDownReport
import dev.taxilane.domain.model.ComposeLeftoversReport
import dev.taxilane.domain.model.ComposeResource
import dev.taxilane.domain.model.DaemonProcess
import dev.taxilane.domain.model.DaemonStopReport
import dev.taxilane.domain.model.DerivedDataDeletion
import dev.taxilane.domain.model.DerivedDataListing
import dev.taxilane.domain.model.DerivedDataQuota
import dev.taxilane.domain.model.DerivedDataQuotaMode
import dev.taxilane.domain.model.DerivedDataTrim
import dev.taxilane.domain.model.EmulatorState
import dev.taxilane.domain.model.MavenDaemonProcess
import dev.taxilane.domain.model.MavenDaemonStopReport
import dev.taxilane.domain.model.MeasuredSize
import dev.taxilane.domain.model.PackageCacheSizes
import dev.taxilane.domain.model.PoolUsage
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ResourceKind
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.model.SimulatorDevice
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeComposeProject
import dev.taxilane.domain.model.WorktreeEmulator
import dev.taxilane.domain.model.WorktreeSimulator
import dev.taxilane.domain.usecase.DeviceStart
import dev.taxilane.domain.usecase.GradleTrim
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow

internal class MachineFake {
    var daemons: Result<List<DaemonProcess>> = Result.success(emptyList())
    var stopDaemons: Result<DaemonStopReport> = Result.success(DaemonStopReport())
    var derivedData: Result<DerivedDataListing> = Result.success(DerivedDataListing(emptyList(), null))
    var sizes: Map<String, Long?> = emptyMap()
    var measureGate: CompletableDeferred<Unit>? = null
    var compilationCache: Result<Long?> = Result.success(7_000L)
    var packageCaches: Result<PackageCacheSizes> = Result.success(PackageCacheSizes())
    var deletion: Result<DerivedDataDeletion> = Result.success(DerivedDataDeletion())
    var emulatorStates: (ProjectConfig) -> Result<Map<String, WorktreeEmulator>> = { Result.success(emptyMap()) }
    var running: Result<Map<String, EmulatorState>> = Result.success(emptyMap())
    var startedEmulator: Result<DeviceStart<WorktreeEmulator>> = Result.failure(IllegalStateException("no emulator"))
    var pools: Map<ResourceKind, PoolUsage> = emptyMap()
    var trim: Result<GradleTrim> = Result.success(GradleTrim(limit = null))
    var settings = ResourceSettings()
    var stopEmulator: Result<WorktreeEmulator?> = Result.success(null)
    var stopSerials: Result<List<WorktreeEmulator>> = Result.success(emptyList())
    var simulatorStates: (ProjectConfig) -> Result<Map<String, WorktreeSimulator>> = { Result.success(emptyMap()) }
    var startedSimulator: Result<DeviceStart<WorktreeSimulator>> = Result.failure(IllegalStateException("no simulator"))
    var orphans: Result<List<SimulatorDevice>> = Result.success(emptyList())
    var deleteSimulators: Result<List<String>>? = null
    var derivedDataTrim: (Long) -> Result<DerivedDataTrim> = { Result.success(DerivedDataTrim(it, 0L, 0L)) }
    var quota: suspend (ResourceSettings) -> DerivedDataQuota = { settings ->
        DerivedDataQuota(settings.quotaMode, settings.fixedDerivedDataQuotaBytes.takeIf { settings.quotaMode == DerivedDataQuotaMode.FIXED })
    }
    var mavenDaemons: Result<List<MavenDaemonProcess>> = Result.success(emptyList())
    var stopMaven: Result<MavenDaemonStopReport> = Result.success(MavenDaemonStopReport())
    var composeProjects: Result<List<WorktreeComposeProject>> = Result.success(emptyList())
    var leftovers: Result<List<ComposeResource>> = Result.success(emptyList())
    var leftoversRemoval = ComposeLeftoversReport()
    var downReport = ComposeDownReport()
    var deviceGate: CompletableDeferred<Unit>? = null

    val composeRoots = mutableListOf<String?>()
    val removedLeftovers = mutableListOf<String>()
    val stoppedSerials = mutableListOf<List<String>>()
    var compilationCacheMeasurements = 0
    var daemonListings = 0
    var derivedDataListings = 0
    var trims = 0
    var quotaResolutions = 0
    var quotaGate: CompletableDeferred<Unit>? = null

    fun useCases() = machineUseCases { fake ->
        fake.listDaemons = { daemonListings++; daemons }
        fake.stopDaemons = { deviceGate?.await(); stopDaemons }
        fake.listDerivedData = { derivedDataListings++; derivedData }
        fake.measureDerivedData = { folders, _ ->
            flow {
                folders.forEach { folder ->
                    measureGate?.await()
                    emit(MeasuredSize(folder.path, sizes[folder.path]))
                }
            }
        }
        fake.measureCompilationCache = { compilationCacheMeasurements++; compilationCache }
        fake.measurePackageCaches = { packageCaches }
        fake.deleteOrphanedDerivedData = { deviceGate?.await(); deletion }
        fake.readEmulatorStates = { config, _ -> emulatorStates(config) }
        fake.readRunningEmulators = { running }
        fake.startEmulator = { _, _ -> startedEmulator }
        fake.readPool = { kind, _, _, _ -> pools[kind]?.let { Result.success(it) } ?: Result.failure(IllegalStateException("no pool")) }
        fake.trimGradleDaemons = { trims++; trim }
        fake.resourceSettings = { settings }
        fake.stopEmulator = { _, _ -> deviceGate?.await(); stopEmulator }
        fake.stopEmulatorSerials = { _, serials -> deviceGate?.await(); stoppedSerials += serials; stopSerials }
        fake.readSimulatorStates = { config, _ -> simulatorStates(config) }
        fake.startSimulator = { _, _ -> startedSimulator }
        fake.stopSimulator = { _, _ -> Result.success(null) }
        fake.readSimulatorOrphans = { orphans }
        fake.deleteSimulators = { udids -> deviceGate?.await(); deleteSimulators ?: Result.success(udids) }
        fake.trimDerivedData = { quotaBytes, _, _ -> derivedDataTrim(quotaBytes) }
        fake.resolveDerivedDataQuota = { settings, _ -> quotaResolutions++; quotaGate?.await(); quota(settings) }
        fake.listMavenDaemons = { mavenDaemons }
        fake.stopMavenDaemons = { deviceGate?.await(); stopMaven }
        fake.listComposeProjects = { _, _, root -> composeRoots += root; composeProjects }
        fake.takeDownComposeProjects = { deviceGate?.await(); downReport }
        fake.listComposeLeftovers = { _, _ -> leftovers }
        fake.removeComposeLeftovers = { config, _, _ -> deviceGate?.await(); removedLeftovers += config.baseRepositoryPath; leftoversRemoval }
    }

    companion object {
        fun project(id: String, worktreesRoot: String = "/home/dev/projects") = Project(
            id = id,
            name = id,
            config = ProjectConfig(baseRepositoryPath = "/home/dev/projects/$id", worktreesRoot = worktreesRoot, secretFiles = emptyList()),
        )

        fun worktree(name: String) = Worktree(path = "/home/dev/projects/$name", branch = "feature/$name")

        fun machineProject(id: String, worktrees: List<Worktree>?, vararg declares: MachineResource, compilationCache: Boolean = false, worktreesRoot: String = "/home/dev/projects") =
            MachineProject(project(id, worktreesRoot), worktrees, declares.toSet(), compilationCache = compilationCache)
    }
}

package dev.taxilane.ui.machine

import dev.taxilane.MachineUseCases
import dev.taxilane.domain.model.BuildTurnState
import dev.taxilane.domain.model.ComposeDownReport
import dev.taxilane.domain.model.ComposeLeftoversReport
import dev.taxilane.domain.model.ComposeResource
import dev.taxilane.domain.model.DaemonProcess
import dev.taxilane.domain.model.DaemonStopReport
import dev.taxilane.domain.model.DerivedDataDeletion
import dev.taxilane.domain.model.DerivedDataFolder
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
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ResourceKind
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.model.SimulatorDevice
import dev.taxilane.domain.model.SwiftBuildDeletion
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeComposeProject
import dev.taxilane.domain.model.WorktreeEmulator
import dev.taxilane.domain.model.WorktreeSimulator
import dev.taxilane.domain.usecase.DeviceStart
import dev.taxilane.domain.usecase.GradleTrim
import kotlinx.coroutines.flow.Flow

class MachineUseCasesFixture {
    lateinit var listDaemons: suspend (worktreePaths: List<String>) -> Result<List<DaemonProcess>>
    lateinit var stopDaemons: suspend (List<Long>?) -> Result<DaemonStopReport>
    lateinit var listDerivedData: suspend (List<MachineProject>) -> Result<DerivedDataListing>
    lateinit var measureDerivedData: (List<DerivedDataFolder>, Boolean) -> Flow<MeasuredSize>
    lateinit var measureCompilationCache: suspend () -> Result<Long?>
    lateinit var deleteOrphanedDerivedData: suspend () -> Result<DerivedDataDeletion>
    lateinit var readEmulatorStates: suspend (ProjectConfig, List<Worktree>) -> Result<Map<String, WorktreeEmulator>>
    lateinit var readRunningEmulators: suspend (ProjectConfig) -> Result<Map<String, EmulatorState>>
    lateinit var startEmulator: suspend (ProjectConfig, String) -> Result<DeviceStart<WorktreeEmulator>>
    lateinit var readPool: suspend (ResourceKind, ProjectConfig, List<Worktree>?, List<DaemonProcess>?) -> Result<PoolUsage>
    lateinit var trimGradleDaemons: suspend (List<Worktree>?) -> Result<GradleTrim>
    lateinit var resourceSettings: () -> ResourceSettings
    lateinit var stopEmulator: suspend (ProjectConfig, String) -> Result<WorktreeEmulator?>
    lateinit var stopEmulatorSerials: suspend (ProjectConfig, List<String>) -> Result<List<WorktreeEmulator>>
    lateinit var readSimulatorStates: suspend (ProjectConfig, List<Worktree>) -> Result<Map<String, WorktreeSimulator>>
    lateinit var startSimulator: suspend (ProjectConfig, String) -> Result<DeviceStart<WorktreeSimulator>>
    lateinit var stopSimulator: suspend (ProjectConfig, String) -> Result<WorktreeSimulator?>
    lateinit var readSimulatorOrphans: suspend (ProjectConfig) -> Result<List<SimulatorDevice>>
    lateinit var deleteSimulators: suspend (List<String>) -> Result<List<String>>
    var deleteUnusedSwiftBuilds: suspend (List<MachineProject>) -> Result<SwiftBuildDeletion> = { Result.success(SwiftBuildDeletion()) }
    var trimDerivedData: suspend (Long, List<MachineProject>, DerivedDataListing) -> Result<DerivedDataTrim> = { quotaBytes, _, _ -> Result.success(DerivedDataTrim(quotaBytes, 0L, 0L)) }
    var resolveDerivedDataQuota: suspend (ResourceSettings, Long) -> DerivedDataQuota = { settings, _ -> DerivedDataQuota(settings.quotaMode, settings.fixedDerivedDataQuotaBytes.takeIf { settings.quotaMode == DerivedDataQuotaMode.FIXED }) }
    var listMavenDaemons: suspend () -> Result<List<MavenDaemonProcess>> = { Result.success(emptyList()) }
    var stopMavenDaemons: suspend (List<Long>?) -> Result<MavenDaemonStopReport> = { Result.success(MavenDaemonStopReport()) }
    var listComposeProjects: suspend (ProjectConfig, List<Worktree>, String?) -> Result<List<WorktreeComposeProject>> = { _, _, _ -> Result.success(emptyList()) }
    var takeDownComposeProjects: suspend (List<String>) -> ComposeDownReport = { ComposeDownReport() }
    var listComposeLeftovers: suspend (ProjectConfig, List<Worktree>) -> Result<List<ComposeResource>> = { _, _ -> Result.success(emptyList()) }
    var removeComposeLeftovers: suspend (ProjectConfig, List<ComposeResource>, Boolean) -> ComposeLeftoversReport = { _, _, _ -> ComposeLeftoversReport() }
    var measurePackageCaches: suspend () -> Result<PackageCacheSizes> = { Result.success(PackageCacheSizes()) }
    var readBuildTurn: suspend () -> Result<BuildTurnState> = { Result.success(BuildTurnState.EMPTY) }

    fun build() = MachineUseCases(
        listDaemons = listDaemons,
        stopDaemons = stopDaemons,
        listDerivedData = listDerivedData,
        measureDerivedData = measureDerivedData,
        measureCompilationCache = measureCompilationCache,
        deleteOrphanedDerivedData = deleteOrphanedDerivedData,
        readEmulatorStates = readEmulatorStates,
        readRunningEmulators = readRunningEmulators,
        startEmulator = startEmulator,
        readPool = readPool,
        trimGradleDaemons = trimGradleDaemons,
        resourceSettings = resourceSettings,
        stopEmulator = stopEmulator,
        stopEmulatorSerials = stopEmulatorSerials,
        readSimulatorStates = readSimulatorStates,
        startSimulator = startSimulator,
        stopSimulator = stopSimulator,
        readSimulatorOrphans = readSimulatorOrphans,
        deleteSimulators = deleteSimulators,
        deleteUnusedSwiftBuilds = deleteUnusedSwiftBuilds,
        trimDerivedData = trimDerivedData,
        resolveDerivedDataQuota = resolveDerivedDataQuota,
        listMavenDaemons = listMavenDaemons,
        stopMavenDaemons = stopMavenDaemons,
        listComposeProjects = listComposeProjects,
        takeDownComposeProjects = takeDownComposeProjects,
        listComposeLeftovers = listComposeLeftovers,
        removeComposeLeftovers = removeComposeLeftovers,
        measurePackageCaches = measurePackageCaches,
        readBuildTurn = readBuildTurn,
    )
}

fun machineUseCases(configure: (MachineUseCasesFixture) -> Unit): MachineUseCases = MachineUseCasesFixture().also(configure).build()

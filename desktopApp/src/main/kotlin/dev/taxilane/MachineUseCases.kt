package dev.taxilane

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
import dev.taxilane.ui.machine.MachineProject
import kotlinx.coroutines.flow.Flow

class MachineUseCases(
    val listDaemons: suspend (worktreePaths: List<String>) -> Result<List<DaemonProcess>>,
    val stopDaemons: suspend (List<Long>?) -> Result<DaemonStopReport>,
    val listDerivedData: suspend (List<MachineProject>) -> Result<DerivedDataListing>,
    val measureDerivedData: (List<DerivedDataFolder>, Boolean) -> Flow<MeasuredSize>,
    val measureCompilationCache: suspend () -> Result<Long?>,
    val deleteOrphanedDerivedData: suspend () -> Result<DerivedDataDeletion>,
    val readEmulatorStates: suspend (ProjectConfig, List<Worktree>) -> Result<Map<String, WorktreeEmulator>>,
    val readRunningEmulators: suspend (ProjectConfig) -> Result<Map<String, EmulatorState>>,
    val startEmulator: suspend (ProjectConfig, String) -> Result<DeviceStart<WorktreeEmulator>>,
    val readPool: suspend (ResourceKind, ProjectConfig, List<Worktree>?, List<DaemonProcess>?) -> Result<PoolUsage>,
    val trimGradleDaemons: suspend (List<Worktree>?) -> Result<GradleTrim>,
    val resourceSettings: () -> ResourceSettings,
    val stopEmulator: suspend (ProjectConfig, String) -> Result<WorktreeEmulator?>,
    val stopEmulatorSerials: suspend (ProjectConfig, List<String>) -> Result<List<WorktreeEmulator>>,
    val readSimulatorStates: suspend (ProjectConfig, List<Worktree>) -> Result<Map<String, WorktreeSimulator>>,
    val startSimulator: suspend (ProjectConfig, String) -> Result<DeviceStart<WorktreeSimulator>>,
    val stopSimulator: suspend (ProjectConfig, String) -> Result<WorktreeSimulator?>,
    val readSimulatorOrphans: suspend (ProjectConfig) -> Result<List<SimulatorDevice>>,
    val deleteSimulators: suspend (List<String>) -> Result<List<String>>,
    val deleteUnusedSwiftBuilds: suspend (List<MachineProject>) -> Result<SwiftBuildDeletion>,
    val trimDerivedData: suspend (Long, List<MachineProject>, DerivedDataListing) -> Result<DerivedDataTrim>,
    val resolveDerivedDataQuota: suspend (ResourceSettings, Long) -> DerivedDataQuota,
    val listMavenDaemons: suspend () -> Result<List<MavenDaemonProcess>>,
    val stopMavenDaemons: suspend (List<Long>?) -> Result<MavenDaemonStopReport>,
    val listComposeProjects: suspend (ProjectConfig, List<Worktree>, String?) -> Result<List<WorktreeComposeProject>>,
    val takeDownComposeProjects: suspend (List<String>) -> ComposeDownReport,
    val listComposeLeftovers: suspend (ProjectConfig, List<Worktree>) -> Result<List<ComposeResource>>,
    val removeComposeLeftovers: suspend (ProjectConfig, List<ComposeResource>, Boolean) -> ComposeLeftoversReport,
    val measurePackageCaches: suspend () -> Result<PackageCacheSizes>,
    val readBuildTurn: suspend () -> Result<BuildTurnState>,
)

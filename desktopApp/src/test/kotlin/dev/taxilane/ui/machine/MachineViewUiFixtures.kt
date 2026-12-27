package dev.taxilane.ui.machine

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import dev.taxilane.MachineUseCases
import dev.taxilane.domain.model.ComposeDownReport
import dev.taxilane.domain.model.ComposeLeftoversReport
import dev.taxilane.domain.model.ComposeResource
import dev.taxilane.domain.model.DaemonProcess
import dev.taxilane.domain.model.DaemonStopReport
import dev.taxilane.domain.model.DerivedDataDeletion
import dev.taxilane.domain.usecase.DeviceStart
import dev.taxilane.domain.model.DerivedDataFolder
import dev.taxilane.domain.model.DerivedDataListing
import dev.taxilane.domain.model.MavenDaemonProcess
import dev.taxilane.domain.model.MavenDaemonStopReport
import dev.taxilane.domain.model.MeasuredSize
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.PoolUsage
import dev.taxilane.domain.model.ResourceKind
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.model.SimulatorDevice
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeComposeProject
import dev.taxilane.domain.model.WorktreeSimulator
import dev.taxilane.domain.usecase.GradleTrim
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.LocalStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

val viewProject = Project("main-repo", "main-repo", ProjectConfig("/home/dev/projects/main-repo", "/home/dev/projects/worktrees", emptyList()))
val viewMainWorktree = Worktree("/home/dev/projects/main-repo", "develop", isMain = true)
val viewTaskWorktree = Worktree("/home/dev/projects/worktrees/TASK-1", "feature/TASK-1")

fun viewMachineProject(vararg resources: MachineResource) =
    MachineProject(viewProject, listOf(viewMainWorktree, viewTaskWorktree), resources.toSet())

fun viewUseCases(
    listDaemons: suspend (List<String>) -> Result<List<DaemonProcess>> = { Result.success(emptyList()) },
    stopDaemons: suspend (List<Long>?) -> Result<DaemonStopReport> = { Result.success(DaemonStopReport()) },
    listDerivedData: suspend (List<MachineProject>) -> Result<DerivedDataListing> = { Result.success(DerivedDataListing(emptyList(), null)) },
    measureDerivedData: (List<DerivedDataFolder>, Boolean) -> Flow<MeasuredSize> = { _, _ -> emptyFlow() },
    deleteOrphanedDerivedData: suspend () -> Result<DerivedDataDeletion> = { Result.success(DerivedDataDeletion()) },
    readSimulatorStates: suspend (ProjectConfig, List<Worktree>) -> Result<Map<String, WorktreeSimulator>> = { _, _ -> Result.success(emptyMap()) },
    startSimulator: suspend (ProjectConfig, String) -> Result<DeviceStart<WorktreeSimulator>> = { _, _ -> Result.failure(IllegalStateException()) },
    readSimulatorOrphans: suspend (ProjectConfig) -> Result<List<SimulatorDevice>> = { Result.success(emptyList()) },
    readPool: suspend (ResourceKind, ProjectConfig, List<Worktree>?, List<DaemonProcess>?) -> Result<PoolUsage> = { _, _, _, _ -> Result.failure(IllegalStateException()) },
    deleteSimulators: suspend (List<String>) -> Result<List<String>> = { Result.success(it) },
    listMavenDaemons: suspend () -> Result<List<MavenDaemonProcess>> = { Result.success(emptyList()) },
    stopMavenDaemons: suspend (List<Long>?) -> Result<MavenDaemonStopReport> = { Result.success(MavenDaemonStopReport()) },
    listComposeProjects: suspend (ProjectConfig, List<Worktree>, String?) -> Result<List<WorktreeComposeProject>> = { _, _, _ -> Result.success(emptyList()) },
    takeDownComposeProjects: suspend (List<String>) -> ComposeDownReport = { ComposeDownReport(takenDown = it) },
    listComposeLeftovers: suspend (ProjectConfig, List<Worktree>) -> Result<List<ComposeResource>> = { _, _ -> Result.success(emptyList()) },
    removeComposeLeftovers: suspend (ProjectConfig, List<ComposeResource>, Boolean) -> ComposeLeftoversReport = { _, _, _ -> ComposeLeftoversReport() },
) = machineUseCases { fake ->
    fake.listDaemons = listDaemons
    fake.stopDaemons = stopDaemons
    fake.listDerivedData = listDerivedData
    fake.measureDerivedData = measureDerivedData
    fake.measureCompilationCache = { Result.success(null) }
    fake.deleteOrphanedDerivedData = deleteOrphanedDerivedData
    fake.readEmulatorStates = { _, _ -> Result.success(emptyMap()) }
    fake.readRunningEmulators = { Result.success(emptyMap()) }
    fake.startEmulator = { _, _ -> Result.failure(IllegalStateException()) }
    fake.readPool = readPool
    fake.trimGradleDaemons = { Result.success(GradleTrim(limit = null)) }
    fake.resourceSettings = { ResourceSettings() }
    fake.stopEmulator = { _, _ -> Result.success(null) }
    fake.stopEmulatorSerials = { _, _ -> Result.success(emptyList()) }
    fake.readSimulatorStates = readSimulatorStates
    fake.startSimulator = startSimulator
    fake.stopSimulator = { _, _ -> Result.success(null) }
    fake.readSimulatorOrphans = readSimulatorOrphans
    fake.deleteSimulators = deleteSimulators
    fake.listMavenDaemons = listMavenDaemons
    fake.stopMavenDaemons = stopMavenDaemons
    fake.listComposeProjects = listComposeProjects
    fake.takeDownComposeProjects = takeDownComposeProjects
    fake.listComposeLeftovers = listComposeLeftovers
    fake.removeComposeLeftovers = removeComposeLeftovers
}

class ShownMachine(val machine: MachineResources, val job: Job) {
    val opened = mutableListOf<Pair<String, String>>()
}

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.showMachine(
    useCases: MachineUseCases,
    resource: MachineResource,
    projects: List<MachineProject> = listOf(viewMachineProject(resource)),
    view: @Composable (MachineResources, (String, String) -> Unit) -> Unit,
): ShownMachine {
    val job = Job()
    val machine = MachineResources(
        scope = CoroutineScope(Dispatchers.Unconfined + job),
        useCases = useCases,
        projects = { projects },
        pathExists = { true },
        ioDispatcher = Dispatchers.Unconfined,
    )
    val shown = ShownMachine(machine, job)
    machine.show(resource)
    setContent {
        CompositionLocalProvider(LocalStrings provides EnglishStrings) {
            MaterialTheme { view(machine) { projectId, path -> shown.opened += projectId to path } }
        }
    }
    return shown
}

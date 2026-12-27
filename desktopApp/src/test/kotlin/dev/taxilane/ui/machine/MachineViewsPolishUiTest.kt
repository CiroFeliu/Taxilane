package dev.taxilane.ui.machine

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.MachineUseCases
import dev.taxilane.domain.model.AttributedDerivedData
import dev.taxilane.domain.model.ComposeResource
import dev.taxilane.domain.model.ComposeResourceKind
import dev.taxilane.domain.model.DaemonState
import dev.taxilane.domain.model.DerivedDataDeletion
import dev.taxilane.domain.model.DerivedDataFolder
import dev.taxilane.domain.model.DerivedDataListing
import dev.taxilane.domain.model.DerivedDataOwner
import dev.taxilane.domain.model.DerivedDataQuota
import dev.taxilane.domain.model.DerivedDataQuotaMode
import dev.taxilane.domain.model.DerivedDataTrim
import dev.taxilane.domain.model.MavenDaemonProcess
import dev.taxilane.domain.model.PackageCacheSizes
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.usecase.GradleTrim
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.LocalStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.emptyFlow
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class MachineViewsPolishUiTest {

    private val project = Project("main-repo", "main-repo", ProjectConfig("/home/dev/projects/main-repo", "/home/dev/projects", emptyList()))

    private fun useCases(
        mavenDaemons: List<MavenDaemonProcess> = emptyList(),
        derivedData: List<AttributedDerivedData> = emptyList(),
        leftovers: List<ComposeResource> = emptyList(),
    ) = machineUseCases { fake ->
        fake.listDaemons = { Result.success(emptyList()) }
        fake.stopDaemons = { Result.failure(IllegalStateException()) }
        fake.listDerivedData = { Result.success(DerivedDataListing(derivedData, null)) }
        fake.measureDerivedData = { _, _ -> emptyFlow() }
        fake.measureCompilationCache = { Result.success(null) }
        fake.measurePackageCaches = { Result.success(PackageCacheSizes()) }
        fake.deleteOrphanedDerivedData = { Result.success(DerivedDataDeletion()) }
        fake.readEmulatorStates = { _, _ -> Result.success(emptyMap()) }
        fake.readRunningEmulators = { Result.success(emptyMap()) }
        fake.startEmulator = { _, _ -> Result.failure(IllegalStateException()) }
        fake.stopEmulator = { _, _ -> Result.success(null) }
        fake.stopEmulatorSerials = { _, _ -> Result.success(emptyList()) }
        fake.readSimulatorStates = { _, _ -> Result.success(emptyMap()) }
        fake.startSimulator = { _, _ -> Result.failure(IllegalStateException()) }
        fake.stopSimulator = { _, _ -> Result.success(null) }
        fake.readSimulatorOrphans = { Result.success(emptyList()) }
        fake.deleteSimulators = { Result.success(it) }
        fake.readPool = { _, _, _, _ -> Result.failure(IllegalStateException()) }
        fake.trimGradleDaemons = { Result.success(GradleTrim(limit = null)) }
        fake.resourceSettings = { ResourceSettings() }
        fake.trimDerivedData = { quota, _, _ -> Result.success(DerivedDataTrim(quota, 0L, 0L)) }
        fake.resolveDerivedDataQuota = { _, _ -> DerivedDataQuota(DerivedDataQuotaMode.NONE, null) }
        fake.listMavenDaemons = { Result.success(mavenDaemons) }
        fake.listComposeLeftovers = { _, _ -> Result.success(leftovers) }
    }

    private fun ComposeUiTest.show(
        resource: MachineResource,
        useCases: MachineUseCases,
        view: @Composable (MachineResources) -> Unit,
    ): Job {
        val job = Job()
        val machine = MachineResources(
            scope = CoroutineScope(Dispatchers.Unconfined + job),
            useCases = useCases,
            projects = { listOf(MachineProject(project, emptyList(), setOf(resource))) },
            pathExists = { true },
            ioDispatcher = Dispatchers.Unconfined,
        )
        machine.show(resource)
        setContent {
            CompositionLocalProvider(LocalStrings provides EnglishStrings) {
                MaterialTheme { view(machine) }
            }
        }
        return job
    }

    @Test
    fun `maven daemons explain the disabled stop actions and dim the unknown owner`() = runComposeUiTest {
        val daemons = listOf(
            MavenDaemonProcess(1, 100, null, DaemonState.Busy),
            MavenDaemonProcess(2, 100, null, DaemonState.Busy),
            MavenDaemonProcess(3, 100, null, DaemonState.Unknown),
        )
        val job = show(MachineResource.MAVEN_DAEMONS, useCases(mavenDaemons = daemons)) { MavenDaemonsView(it) { _, _ -> } }

        onNodeWithText(EnglishStrings.stopIdleBusyAndUnknown(2, 1)).assertIsDisplayed()
        onNodeWithText("Stop idle daemons").assertIsNotEnabled()
        assertEquals(3, onAllNodesWithTag("owner-unknown", useUnmergedTree = true).fetchSemanticsNodes().size)
        val stops = onAllNodesWithText(EnglishStrings.stopDaemon).fetchSemanticsNodes()
        assertEquals(3, stops.size)
        repeat(3) { onAllNodesWithText(EnglishStrings.stopDaemon)[it].assertIsNotEnabled() }
        job.cancel()
    }

    @Test
    fun `derived data without orphans says why delete orphans is disabled`() = runComposeUiTest {
        val folders = listOf(
            AttributedDerivedData(DerivedDataFolder("/dd/A", "/home/dev/projects/main-repo/App.xcodeproj", 10, null), DerivedDataOwner.OtherProject),
        )
        val job = show(MachineResource.XCODE_DERIVED_DATA, useCases(derivedData = folders)) { XcodeDerivedDataView(it) { _, _ -> } }

        onNodeWithText("No folder is orphaned").assertIsDisplayed()
        onNodeWithText("Delete orphans").assertIsNotEnabled()
        job.cancel()
    }

    @Test
    fun `only volumes left disables the removal that keeps them and says why`() = runComposeUiTest {
        val volume = ComposeResource(ComposeResourceKind.VOLUME, "main-repo-task-9_db", "main-repo-task-9_db", "main-repo-task-9")
        val job = show(MachineResource.COMPOSE_PROJECTS, useCases(leftovers = listOf(volume))) { ComposeProjectsView(it) { _, _ -> } }

        onNodeWithText("Only volumes are left").assertIsDisplayed()
        onNodeWithText(EnglishStrings.removeComposeLeftovers).assertIsNotEnabled()
        onNodeWithText(EnglishStrings.removeComposeLeftoversWithVolumes).assertIsEnabled()
        job.cancel()
    }
}

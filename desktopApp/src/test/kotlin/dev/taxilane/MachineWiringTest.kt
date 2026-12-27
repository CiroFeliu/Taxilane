package dev.taxilane

import dev.taxilane.domain.model.HoldingBuild
import dev.taxilane.domain.model.GradleClient
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.FakeAgentSessionStore
import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeComposeProjectSource
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeDerivedDataSource.Companion.derivedData
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeGradleDaemonSource.Companion.gradleDaemon
import dev.taxilane.domain.FakeMavenDaemonSource
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeSwiftBuildSource
import dev.taxilane.domain.FakeSwiftBuildSource.Companion.swiftBuild
import dev.taxilane.domain.model.ComposeProject
import dev.taxilane.domain.model.ComposeResource
import dev.taxilane.domain.model.ComposeResourceKind
import dev.taxilane.domain.model.DaemonState
import dev.taxilane.domain.model.DerivedDataListing
import dev.taxilane.domain.model.EmulatorProvider
import dev.taxilane.domain.model.EmulatorState
import dev.taxilane.domain.model.IosSimulatorProvider
import dev.taxilane.domain.model.MavenDaemonProcess
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.ResourceKind
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.model.SimulatorState
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.usecase.worktreeComposeProjectName
import dev.taxilane.engine.fakeEnginePorts
import dev.taxilane.ui.machine.MachineProject
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MachineWiringTest {

    private val world = WiringWorld()
    private val task = world.task
    private val worktrees = listOf(world.main, task)
    private val android = FakeAndroidSdk()
    private val simulators = FakeAppleSimulators()
    private val compose = FakeComposeProjectSource()
    private val derivedData = FakeDerivedDataSource(cacheBytes = 7L)
    private val swiftBuilds = FakeSwiftBuildSource(swiftBuild(task.path, Instant.EPOCH))
    private val gradle = FakeGradleDaemonSource(listOf(gradleDaemon(41, DaemonState.Idle(Instant.EPOCH), lastBuildDirectory = task.path)))
    private val maven = FakeMavenDaemonSource(listOf(MavenDaemonProcess(51, 1L, task.path, DaemonState.Idle(Instant.EPOCH))))
    private val orca = FakeOrcaClient(psRows = listOf(OrcaWorktree(task.path, createdByOrca = false)))
    private val sessions = FakeAgentSessionStore()
    private val container = world.container(
        fakeEnginePorts(
            executor = world.executor,
            fileManager = world.files,
            trust = FakeRepositoryTrust(approvesEverything = true),
            provisioningSource = FakeRepositoryProvisioningSource(
                mapOf(world.repository to RepositoryProvisioning(providers = RepositoryProviders(emulator = EmulatorProvider(), iosSimulator = IosSimulatorProvider()))),
            ),
            androidSdk = android,
            appleSimulators = simulators,
            composeProjects = compose,
            derivedData = derivedData,
            swiftBuilds = swiftBuilds,
            gradleDaemons = gradle,
            mavenDaemons = maven,
            orca = orca,
            agentSessions = sessions,
        ),
    )
    private val machine = container.machineUseCases
    private val declaring = listOf(MachineProject(world.project, listOf(world.main, task, task.copy(path = "/gone", isPrunable = true)), emptySet()))

    @AfterTest
    fun cleanUp() = world.close()

    @Test
    fun `daemons are listed and stopped by their process`() = runTest {
        assertEquals(listOf(41L), machine.listDaemons(listOf(task.path)).getOrThrow().map { it.pid })
        assertEquals(listOf(51L), machine.listMavenDaemons().getOrThrow().map { it.pid })

        machine.stopDaemons(listOf(41L)).getOrThrow()
        machine.stopMavenDaemons(listOf(51L)).getOrThrow()

        val killed = world.git.calls.map { it.first }.filter { it.first() == "kill" }.map { it.last() }
        assertEquals(listOf("41", "51"), killed)
    }

    @Test
    fun `a failure listing the daemons reaches the view`() = runTest {
        gradle.failure = WorktreeError.RepositoryNotFound("/gone")

        assertTrue(machine.listDaemons(emptyList()).isFailure)
        assertTrue(machine.trimGradleDaemons(worktrees).isFailure)
    }

    @Test
    fun `the pool counts the daemons and the build turn starts empty`() = runTest {
        val pool = machine.readPool(ResourceKind.GRADLE_DAEMON, world.config, worktrees, null).getOrThrow()

        assertEquals(1, pool.holders.size)
        assertTrue(machine.trimGradleDaemons(worktrees).isSuccess)
        assertEquals(emptyList(), machine.readBuildTurn().getOrThrow().running)
        assertEquals(ResourceSettings(), machine.resourceSettings())
    }

    @Test
    fun `an emulator started from the machine view is shown in Orca and stopped`() = runTest {
        val started = machine.startEmulator(world.config, task.path).getOrThrow().device

        assertEquals(listOf(task.path to started.serial), orca.attachedEmulators)
        assertEquals(started.serial, machine.readEmulatorStates(world.config, worktrees).getOrThrow().getValue(task.path).serial)
        assertEquals(mapOf(started.serial to EmulatorState.RUNNING), machine.readRunningEmulators(world.config).getOrThrow())

        assertEquals(started.serial, machine.stopEmulator(world.config, task.path).getOrThrow()?.serial)
        assertEquals(listOf(started.serial), android.stopped)
        assertEquals(emptyList(), machine.stopEmulatorSerials(world.config, emptyList()).getOrThrow())
    }

    @Test
    fun `a simulator started from the machine view is shown in Orca and stopped`() = runTest {
        val started = machine.startSimulator(world.config, task.path).getOrThrow().device

        assertEquals(listOf(task.path to started.udid), orca.attachedEmulators)
        assertEquals(started.udid, machine.readSimulatorStates(world.config, worktrees).getOrThrow().getValue(task.path).udid)

        machine.stopSimulator(world.config, task.path).getOrThrow()
        assertEquals(listOf(started.udid), simulators.shutDown)
    }

    @Test
    fun `a device doesn't take Orca's view from the worktree's other one`() = runTest {
        val emulator = machine.startEmulator(world.config, task.path).getOrThrow().device
        machine.startSimulator(world.config, task.path).getOrThrow()
        machine.startEmulator(world.config, task.path).getOrThrow()

        assertEquals(listOf(task.path to emulator.serial), orca.attachedEmulators)
    }

    @Test
    fun `a device that can't start isn't shown in Orca`() = runTest {
        android.missing = true
        simulators.createFailure = IllegalStateException("no space")

        assertTrue(machine.startEmulator(world.config, task.path).isFailure)
        assertTrue(machine.startSimulator(world.config, task.path).isFailure)
        assertTrue(machine.readRunningEmulators(world.config).isFailure)
        assertEquals(emptyList(), orca.attachedEmulators)
    }

    @Test
    fun `orphaned simulators are found and deleted`() = runTest {
        simulators.addExisting("LOST", "Taxilane · main-repo · gone", SimulatorState.SHUTDOWN)

        assertEquals(listOf("LOST"), machine.readSimulatorOrphans(world.config).getOrThrow().map { it.udid })
        assertEquals(listOf("LOST"), machine.deleteSimulators(listOf("LOST")).getOrThrow())
        assertEquals(listOf("LOST"), simulators.deleted)
    }

    @Test
    fun `Compose projects and leftovers are listed and taken down`() = runTest {
        val name = worktreeComposeProjectName(world.repository, task.path)
        compose.projects = listOf(ComposeProject(name, "running(1)", listOf("${task.path}/compose.yaml")))
        val volume = ComposeResource(ComposeResourceKind.VOLUME, "v1", "sample_data", "sample")
        compose.resources = listOf(volume)

        assertEquals(listOf(name), machine.listComposeProjects(world.config, worktrees, world.config.worktreesRoot).getOrThrow().map { it.project.name })
        assertTrue(machine.listComposeLeftovers(world.config, worktrees).isSuccess)
        machine.takeDownComposeProjects(listOf("sample"))
        assertEquals(listOf("sample" to false), compose.downs)

        machine.removeComposeLeftovers(world.config, listOf(volume), true)
        assertEquals(listOf(volume), compose.removals)
    }

    @Test
    fun `derived data is listed for the worktrees of the projects that declare it`() = runTest {
        val own = derivedData("App-own", "${task.path}/App.xcodeproj", sizeBytes = null)
        val orphan = derivedData("App-orphan", "/home/dev/gone/App.xcodeproj")
        derivedData.existing = listOf(own, orphan)
        derivedData.existingProjects = setOf(own.workspacePath)
        derivedData.sizes[own.path] = 300L

        val listing = machine.listDerivedData(declaring).getOrThrow()
        assertTrue(own.path in listing.folders.map { it.folder.path })
        assertEquals(listOf(300L), machine.measureDerivedData(listOf(own), true).toList().mapNotNull { it.sizeBytes }.distinct())
        assertEquals(7L, machine.measureCompilationCache().getOrThrow())
        assertTrue(machine.measurePackageCaches().isSuccess)
        assertEquals(ResourceSettings().quotaMode, machine.resolveDerivedDataQuota(ResourceSettings(), 0L).mode)

        machine.deleteOrphanedDerivedData().getOrThrow()
        assertEquals(listOf(orphan.path), derivedData.deleted)
    }

    @Test
    fun `derived data over its quota and unused Swift builds are deleted`() = runTest {
        val own = derivedData("App-own", "${task.path}/App.xcodeproj", sizeBytes = 900L)
        derivedData.existing = listOf(own)
        derivedData.existingProjects = setOf(own.workspacePath)

        assertEquals(1L, machine.trimDerivedData(1L, declaring, DerivedDataListing(emptyList(), null)).getOrThrow().quotaBytes)
        assertTrue(machine.deleteUnusedSwiftBuilds(declaring).isSuccess)
        assertEquals(listOf("${task.path}/.build"), swiftBuilds.deleted)
        assertFalse(machine.deleteUnusedSwiftBuilds(listOf(MachineProject(world.project, null, emptySet()))).isFailure)
    }

    @Test
    fun `a build names the agent session that runs it`() = runTest {
        val client = GradleClient(pid = 7, tasks = listOf("test"), ancestors = listOf(9L))
        gradle.daemons = listOf(gradleDaemon(41, DaemonState.Busy).copy(holder = HoldingBuild(task.path, null, client)))
        sessions.write(task.path, AgentSessionRecord("session-1", "claude", AgentState.WORKING, 0L, pid = 9L))

        assertEquals("session-1", machine.listDaemons(listOf(task.path)).getOrThrow().single().holder?.client?.session?.sessionId)
    }
}

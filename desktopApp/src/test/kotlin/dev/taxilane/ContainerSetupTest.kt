package dev.taxilane

import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakeDesktopTurnStore
import dev.taxilane.domain.FakePhysicalDeviceLeaseStore
import dev.taxilane.domain.FakePhysicalDevices
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.model.DesktopTurn
import dev.taxilane.domain.model.DeviceLeases
import dev.taxilane.domain.model.PhysicalDeviceLease
import dev.taxilane.domain.io.ProjectRepository
import dev.taxilane.domain.model.Project
import dev.taxilane.ui.machine.PendingDeviceAction
import dev.taxilane.domain.FakeReleaseSource
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.usecase.Activity
import dev.taxilane.domain.model.DeviceConnection
import dev.taxilane.domain.model.DevicePlatform
import dev.taxilane.domain.model.IosSimulatorProvider
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.PhysicalDevice
import dev.taxilane.domain.model.PhysicalDeviceListing
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.usecase.AgentSearch
import dev.taxilane.domain.usecase.OrcaSyncItem
import dev.taxilane.engine.fakeEnginePorts
import dev.taxilane.ui.projectconfig.RepositoryInspection
import dev.taxilane.ui.shell.InstallationCheckResult
import dev.taxilane.ui.shell.ManualUpdateResult
import dev.taxilane.ui.shell.TourStep
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContainerSetupTest {

    private val world = WiringWorld()
    private val simulators = FakeAppleSimulators()
    private val kmp = FakeKmpTestWiring(nonMultiplatformRepositories = setOf("/home/dev/projects/other"))
    private val orca = FakeOrcaClient(psRows = listOf(OrcaWorktree(world.task.path, createdByOrca = false)))
    private val phone = PhysicalDevice(DevicePlatform.ANDROID, "R5CT10ABCDE", "R5CT10ABCDE", DeviceConnection.USB)
    private val devices = FakePhysicalDevices(PhysicalDeviceListing(listOf(phone)))
    private val leases = FakePhysicalDeviceLeaseStore()
    private val turns = FakeDesktopTurnStore(DesktopTurn("/admin", world.task.path, 0L, Long.MAX_VALUE))
    private val releases = FakeReleaseSource { Result.success(emptyList()) }
    private val ports = fakeEnginePorts(
        executor = world.executor,
        fileManager = world.files,
        trust = FakeRepositoryTrust(approvesEverything = true),
        provisioningSource = FakeRepositoryProvisioningSource(
            mapOf(world.repository to RepositoryProvisioning(providers = RepositoryProviders(iosSimulator = IosSimulatorProvider()))),
        ),
        androidSdk = FakeAndroidSdk(avds = listOf("Pixel_9")),
        appleSimulators = simulators,
        kmpTestWiring = kmp,
        orca = orca,
        herdrApp = FakeHerdrAppClient(),
        physicalDevices = listOf(devices),
        deviceLeases = leases,
        desktopTurns = turns,
    )
    private val container = world.container(ports, releases)

    @AfterTest
    fun cleanUp() = world.close()

    @Test
    fun `settings and logs are written in the home it is given`() {
        val agent = world.config.agentLaunchConfig.copy(agentCommand = "codex")
        container.worktreeUseCases(world.config.copy(additionalAgents = listOf(agent))).agents.choose(world.task.path, agent)

        assertTrue(File(world.home, ".taxilane/settings.json").readText().contains("codex", ignoreCase = true))
        assertTrue(container.files.logs.startsWith(world.home.toPath()))
    }

    @Test
    fun `the simulator setup reads the runtimes and wires Kotlin Multiplatform`() = runTest {
        val setup = container.simulatorSetup

        assertTrue(setup.isAvailable(world.repository))
        assertFalse(setup.isAvailable("/home/dev/projects/other"))
        assertEquals(simulators.installedRuntimes, setup.runtimes().getOrThrow())
        assertTrue(setup.usesKotlinMultiplatform(world.repository))
        assertFalse(setup.usesKotlinMultiplatform("/home/dev/projects/other"))
        assertFalse(setup.isWired(world.repository))
        setup.installInitScript().getOrThrow()
        assertTrue(setup.isWired(world.repository))
        assertTrue(setup.isInitScriptInstalled())
        setup.uninstallInitScript().getOrThrow()
        assertFalse(kmp.installed)
        kmp.wiredRepositories = setOf(world.repository)
        assertTrue(setup.isWired(world.repository))
        assertEquals(kmp.initScriptPath(), setup.initScriptPath)
        assertTrue(setup.snippet.isNotBlank())
    }

    @Test
    fun `the installation check runs and its report joins the diagnostics`() = runTest {
        container.installationCheck.run()

        val report = assertIs<InstallationCheckResult.Done>(container.installationCheck.result).report
        assertTrue(report.checks.isNotEmpty())
        assertTrue(container.diagnosticReport.build().isNotBlank())
    }

    @Test
    fun `every installed runner is found`() = runTest {
        container.tools.refresh()

        assertEquals(RunnerId.entries.toSet(), container.tools.detected?.runners?.toSet())
    }

    @Test
    fun `Orca's board is updated once its worktrees have been read`() = runTest {
        val item = OrcaSyncItem(world.task, null, emptyList(), Activity.Unfinished)

        container.syncOrca(listOf(item))
        assertEquals(emptyList(), orca.updates)

        container.detectSessions(listOf(AgentSearch(listOf("claude"), listOf(world.task))))
        container.syncOrca(listOf(item))
        assertEquals(listOf(world.task.path), orca.updates.map { it.first })
    }

    @Test
    fun `the project form inspects a folder's repository`() = runTest {
        assertEquals(RepositoryInspection(world.repository, "develop"), container.inspectRepository("${world.repository}/src").getOrThrow())
        assertTrue(container.inspectRepository("/elsewhere").isFailure)
        world.repositoryAt("/home/dev/projects/bare").let { it.branches.clear(); it.remoteBranches.clear() }
        assertNull(container.inspectRepository("/home/dev/projects/bare").getOrThrow().mainBranch)
        assertEquals(listOf("Pixel_9"), container.loadAvds(world.repository).getOrThrow())
        assertNotNull(container.listLocalFolder(world.repository))
        assertNull(container.listLocalFolder("/elsewhere"))
        assertNotNull(container.detectStacks(world.repository))
        assertTrue("local.properties" in container.detectMobileSecrets(world.config).toString())
        assertEquals(listOf("local.properties"), container.listLocalFileCandidates(world.config).map { it.path })
        assertNotNull(container.projectConfigViewModel(existingProject = null))
    }

    @Test
    fun `physical devices are read once a project declares a mobile provider and managed by id`() = runTest {
        container.physicalDevices.refresh()
        assertNull(container.physicalDevices.state)
        container.declaresMobileProviders = { true }
        container.physicalDevices.refresh()

        val watch = container.physicalDevices
        fun device() = watch.devices.single()
        assertEquals(listOf(phone.id), watch.devices.map { it.device.id })

        watch.lend(device())
        assertTrue(device().device.lent)
        watch.request(PendingDeviceAction.Rename(device()))
        watch.confirm("pixel")
        assertEquals("pixel", device().device.alias)
        watch.withdraw(device())
        assertFalse(device().device.lent)
        leases.leases = DeviceLeases(listOf(PhysicalDeviceLease(phone.id, phone.platform, "/admin", world.task.path, 0, Long.MAX_VALUE)))
        watch.request(PendingDeviceAction.Release(device()))
        watch.confirm()
        assertEquals(emptyList(), leases.leases.leases)
        devices.connected = emptyList()
        watch.request(PendingDeviceAction.Forget(device()))
        watch.confirm()
        assertEquals(emptyList(), watch.devices)
    }

    @Test
    fun `the tour finds its sample project among the user's`() = runTest {
        container.projectRepository.save(world.project)
        container.tour.start()
        assertEquals(TourStep.WELCOME, container.tour.step)

        container.projectRepository.save(world.project.copy(id = "tour", config = world.config.copy(baseRepositoryPath = container.tourLocation.repository)))
        container.tour.start()
        assertEquals(TourStep.EXISTING, container.tour.step)
    }

    @Test
    fun `updates are looked for in the source it is given`() = runTest {
        container.updates.checkNow()

        assertEquals(1, releases.requests)
        assertIs<ManualUpdateResult>(container.updates.manualResult)
    }

    @Test
    fun `the desktop turn is taken from whoever holds it`() = runTest {
        container.desktopTurn.confirmRelease()

        assertNull(turns.turn)
    }

    @Test
    fun `a machine without leftovers has nothing to migrate`() = runTest {
        container.legacy.migrate()

        assertEquals(emptyList(), container.legacy.report?.failed)
    }

    @Test
    fun `an unreadable project list has no tour in it`() {
        val unreadable = object : ProjectRepository by FakeProjectRepository() {
            override fun list(): List<Project> = error("malformed")
        }

        val tour = world.container(ports.copy(projectRepository = unreadable)).tour
        tour.start()

        assertEquals(TourStep.WELCOME, tour.step)
    }

    @Test
    fun `a repository whose main branch can't be asked for is inspected without it`() = runTest {
        world.git.timesOut = { command, _ -> "symbolic-ref" in command }

        assertNull(container.inspectRepository(world.repository).getOrThrow().mainBranch)
    }
}

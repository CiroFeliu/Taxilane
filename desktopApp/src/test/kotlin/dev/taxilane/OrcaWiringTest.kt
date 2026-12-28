package dev.taxilane

import dev.taxilane.engine.fakeEngine
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakePhysicalDeviceLeaseStore
import dev.taxilane.domain.FakePhysicalDevices
import dev.taxilane.domain.FakeProcessEnvironmentReader
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.DeviceConnection
import dev.taxilane.domain.model.DeviceLeases
import dev.taxilane.domain.model.DevicePlatform
import dev.taxilane.domain.model.IosSimulatorProvider
import dev.taxilane.domain.model.OrcaRepo
import dev.taxilane.domain.model.OrcaTerminal
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.PhysicalDevice
import dev.taxilane.domain.model.PhysicalDeviceLease
import dev.taxilane.domain.model.PhysicalDeviceListing
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.Worktree
import dev.taxilane.engine.AgentRunnerFactory
import dev.taxilane.engine.fakeEnginePorts
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class OrcaWiringTest {

    private val repository = "/home/dev/projects/main-repo"
    private val admin = "$repository/.git/worktrees/TASK-8"
    private val task = Worktree(path = "/home/dev/projects/worktrees/TASK-8", branch = "feature/TASK-8")
    private val codex = AgentLaunchConfig(agentCommand = "codex", useHeadroom = false)
    private val config = ProjectConfig(
        baseRepositoryPath = repository,
        worktreesRoot = "/home/dev/projects/worktrees",
        secretFiles = emptyList(),
        agentLaunchConfig = codex,
    )
    private val phone = PhysicalDevice(DevicePlatform.ANDROID, "R5CT10ABCDE", "R5CT10ABCDE", DeviceConnection.USB)
    private val orca = FakeOrcaClient(
        repos = listOf(OrcaRepo("r1", repository)),
        visibleWorktrees = mapOf("r1" to listOf(OrcaWorktree(task.path, createdByOrca = false))),
        psRows = listOf(OrcaWorktree(task.path, createdByOrca = false)),
        terminals = mapOf(task.path to listOf(OrcaTerminal("term_1", task.path))),
    )
    private val leases = FakePhysicalDeviceLeaseStore(DeviceLeases(listOf(PhysicalDeviceLease(phone.id, phone.platform, admin, task.path, 0, 0))))
    private val provisioning = FakeRepositoryProvisioningSource(
        byRepository = mapOf(repository to RepositoryProvisioning(providers = RepositoryProviders(iosSimulator = IosSimulatorProvider()))),
    )
    private val git = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?) =
            FakeShellCommandExecutor.success(command, "$admin\n$repository/.git\n")
    }
    private val engine = fakeEngine(
        fakeEnginePorts(
            executor = git,
            trust = FakeRepositoryTrust(approvesEverything = true),
            orca = orca,
            physicalDevices = listOf(FakePhysicalDevices(PhysicalDeviceListing(listOf(phone)))),
            deviceLeases = leases,
            provisioningSource = provisioning,
        ),
    )

    private val factory = AgentRunnerFactory(engine, FakeProcessEnvironmentReader(), agentStartTimeout = 1.seconds, isClaudeProcessAlive = { true }, isWindows = false)

    @Test
    fun `opening a worktree in Orca shows the physical device it holds`() = runTest {
        val opening = orcaUseCases(config, engine, factory.orca(takesFocus = true)).open(task, codex).getOrThrow()

        assertEquals("R5CT10ABCDE", opening.physicalDevice)
        assertEquals(listOf("create:${task.path}", "attach:${task.path}:R5CT10ABCDE"), orca.events)
    }

    @Test
    fun `a simulator started from the app is shown in Orca only when the worktree holds no phone`() = runTest {
        engine.startSimulatorShownInOrca(config, task.path).getOrThrow()

        assertEquals(emptyList(), orca.attachedEmulators)

        leases.leases = DeviceLeases()
        val started = engine.startSimulatorShownInOrca(config, task.path).getOrThrow()

        assertEquals(listOf(task.path to started.device.udid), orca.attachedEmulators)
    }

    @Test
    fun `in an Orca that leaves the simulator booted a simulator started from the app is shown beside the held phone`() = runTest {
        orca.version = "1.4.305"

        val started = engine.startSimulatorShownInOrca(config, task.path).getOrThrow()

        assertEquals(listOf(task.path to started.device.udid), orca.attachedEmulators)
    }
}

package dev.taxilane

import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakePhysicalDeviceLeaseStore
import dev.taxilane.domain.FakePhysicalDevices
import dev.taxilane.domain.FakeProcessEnvironmentReader
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.DeviceConnection
import dev.taxilane.domain.model.DeviceLeases
import dev.taxilane.domain.model.DevicePlatform
import dev.taxilane.domain.model.OrcaRepo
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.PhysicalDevice
import dev.taxilane.domain.model.PhysicalDeviceLease
import dev.taxilane.domain.model.PhysicalDeviceListing
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.engine.AgentRunnerFactory
import dev.taxilane.engine.TaxilaneEngine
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
    )
    private val git = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?) =
            FakeShellCommandExecutor.success(command, "$admin\n$repository/.git\n")
    }
    private val engine = TaxilaneEngine(
        fakeEnginePorts(
            executor = git,
            trust = FakeRepositoryTrust(approvesEverything = true),
            orca = orca,
            physicalDevices = listOf(FakePhysicalDevices(PhysicalDeviceListing(listOf(phone)))),
            deviceLeases = FakePhysicalDeviceLeaseStore(DeviceLeases(listOf(PhysicalDeviceLease(phone.id, phone.platform, admin, task.path, 0, 0)))),
        ),
    )

    private val factory = AgentRunnerFactory(engine, FakeProcessEnvironmentReader(), agentStartTimeout = 1.seconds, isClaudeProcessAlive = { true }, isWindows = false)

    @Test
    fun `opening a worktree in Orca shows the physical device it holds`() = runTest {
        val opening = orcaUseCases(config, engine, factory.orca(takesFocus = true)).open(task, codex).getOrThrow()

        assertEquals("R5CT10ABCDE", opening.physicalDevice)
        assertEquals(listOf("attach:${task.path}:R5CT10ABCDE", "create:${task.path}"), orca.events)
    }
}

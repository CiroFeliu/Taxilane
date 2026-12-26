package dev.taxilane.engine

import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakePhysicalDeviceLeaseStore
import dev.taxilane.domain.FakePhysicalDevices
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.io.EnginePorts
import dev.taxilane.domain.io.ProcessEnvironmentReader
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.DeviceConnection
import dev.taxilane.domain.model.DeviceLeases
import dev.taxilane.domain.model.DevicePlatform
import dev.taxilane.domain.model.HerdrAppTerminal
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.OrcaRepo
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.PhysicalDevice
import dev.taxilane.domain.model.PhysicalDeviceLease
import dev.taxilane.domain.model.PhysicalDeviceListing
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.Worktree
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class AgentRunnerFactoryTest {

    private val herdr = FakeHerdrClient()
    private val noEnvironment = object : ProcessEnvironmentReader {
        override suspend fun variable(pid: Long, name: String): String? = null
    }
    private val factory = factoryOver(fakeEnginePorts(herdr = herdr, orca = FakeOrcaClient(installed = false)).copy(herdrApp = FakeHerdrAppClient()))
    private val repository = "/home/dev/projects/main-repo"
    private val task = Worktree(path = "/home/dev/projects/worktrees/TASK-8", branch = "feature/TASK-8")
    private val codex = AgentLaunchConfig(agentCommand = "codex", useHeadroom = false)
    private val config = ProjectConfig(
        baseRepositoryPath = repository,
        worktreesRoot = "/home/dev/projects/worktrees",
        secretFiles = emptyList(),
        agentLaunchConfig = codex,
    )

    private fun factoryOver(ports: EnginePorts) =
        AgentRunnerFactory(TaxilaneEngine(ports), noEnvironment, agentStartTimeout = 1.seconds, isClaudeProcessAlive = { true }, isWindows = false)

    @Test
    fun `each runner is created over its own client`() {
        val runners = RunnerId.entries.associateWith { factory.create(it, takesFocus = true) }

        assertEquals(RunnerId.entries, runners.values.map { it.id })
        assertEquals(listOf(RunnerId.HERDR, RunnerId.HERDR_APP), runners.filterValues { it.isInstalled() }.keys.toList())
    }

    @Test
    fun `the Herdr runner takes the focus only when asked to`() = runTest {
        val multirepo = Multirepo("/home/dev/projects/product", MultirepoDeclaration(), localAgent = AgentLaunchConfig(agentCommand = "codex", useHeadroom = false))

        listOf(true, false).forEach { factory.create(RunnerId.HERDR, takesFocus = it).openMultirepoAgent(multirepo).getOrThrow() }

        assertEquals(listOf(true, false), herdr.focusRequests)
    }

    @Test
    fun `each typed runner is the one created by its id`() {
        val typed = listOf(factory.herdr(takesFocus = true), factory.orca(takesFocus = true), factory.herdrApp(takesFocus = true))

        assertEquals(typed.map { it.id to it::class }, RunnerId.entries.map { it to factory.create(it, takesFocus = true)::class })
    }

    @Test
    fun `the Orca runner shows the physical device the worktree holds`() = runTest {
        val admin = "$repository/.git/worktrees/TASK-8"
        val git = object : ScriptedShellCommandExecutor() {
            override suspend fun respond(command: List<String>, workingDirectory: String?) =
                FakeShellCommandExecutor.success(command, "$admin\n$repository/.git\n")
        }
        val phone = PhysicalDevice(DevicePlatform.ANDROID, "R5CT10ABCDE", "R5CT10ABCDE", DeviceConnection.USB)
        val orca = FakeOrcaClient(
            repos = listOf(OrcaRepo("r1", repository)),
            visibleWorktrees = mapOf("r1" to listOf(OrcaWorktree(task.path, createdByOrca = false))),
        )
        val ports = fakeEnginePorts(
            executor = git,
            trust = FakeRepositoryTrust(approvesEverything = true),
            orca = orca,
            physicalDevices = listOf(FakePhysicalDevices(PhysicalDeviceListing(listOf(phone)))),
            deviceLeases = FakePhysicalDeviceLeaseStore(DeviceLeases(listOf(PhysicalDeviceLease(phone.id, phone.platform, admin, task.path, 0, 0)))),
        )

        val opening = factoryOver(ports).orca(takesFocus = true).open(config, task, codex, newSession = false).getOrThrow()

        assertEquals("R5CT10ABCDE", opening.physicalDevice)
        assertEquals(listOf(task.path to "R5CT10ABCDE"), orca.attachedEmulators)
    }

    @Test
    fun `the Herdr app runner focuses the terminal it is given`() = runTest {
        val terminals = listOf("t8", "t9").map { HerdrAppTerminal(it, task.path, AgentState.IDLE, shownAs = "TASK-8 / 1", agent = "codex") }
        val app = FakeHerdrAppClient(terminals = terminals)

        factoryOver(fakeEnginePorts().copy(herdrApp = app)).herdrApp(takesFocus = true)
            .open(config, task, codex, newSession = false, terminal = "t9").getOrThrow()

        assertEquals(listOf("t9"), app.focused)
    }
}

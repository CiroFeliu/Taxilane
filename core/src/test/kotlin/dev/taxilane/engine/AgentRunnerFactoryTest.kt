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
import dev.taxilane.domain.model.GroupWorktree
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
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.model.EnvironmentDeclaration
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.WorktreeGroup
import dev.taxilane.domain.model.parseEnvironmentVariable
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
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

    private fun factoryOver(ports: EnginePorts, isWindows: Boolean = false) =
        AgentRunnerFactory(fakeEngine(ports), noEnvironment, agentStartTimeout = 1.seconds, isClaudeProcessAlive = { true }, isWindows = isWindows)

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

    private val phone = PhysicalDevice(DevicePlatform.ANDROID, "R5CT10ABCDE", "R5CT10ABCDE", DeviceConnection.USB)

    private fun portsWithHeldPhone(orca: FakeOrcaClient): EnginePorts {
        val admin = "$repository/.git/worktrees/TASK-8"
        val git = object : ScriptedShellCommandExecutor() {
            override suspend fun respond(command: List<String>, workingDirectory: String?) =
                FakeShellCommandExecutor.success(command, "$admin\n$repository/.git\n")
        }
        return fakeEnginePorts(
            executor = git,
            trust = FakeRepositoryTrust(approvesEverything = true),
            orca = orca,
            physicalDevices = listOf(FakePhysicalDevices(PhysicalDeviceListing(listOf(phone)))),
            deviceLeases = FakePhysicalDeviceLeaseStore(DeviceLeases(listOf(PhysicalDeviceLease(phone.id, phone.platform, admin, task.path, 0, 0)))),
        )
    }

    private fun orcaShowingTask() = FakeOrcaClient(
        repos = listOf(OrcaRepo("r1", repository)),
        visibleWorktrees = mapOf("r1" to listOf(OrcaWorktree(task.path, createdByOrca = false))),
    )

    @Test
    fun `the Orca runner shows the physical device the worktree holds`() = runTest {
        val orca = orcaShowingTask()

        val opening = factoryOver(portsWithHeldPhone(orca)).orca(takesFocus = true).open(config, task, codex, newSession = false).getOrThrow()

        assertEquals("R5CT10ABCDE", opening.physicalDevice)
        assertEquals(listOf(task.path to "R5CT10ABCDE"), orca.attachedEmulators)
    }

    @Test
    fun `the Orca runner shows the physical device a group's member holds`() = runTest {
        val orca = orcaShowingTask()
        val group = WorktreeGroup("feature/TASK-8", listOf(GroupWorktree("app", config, task)))

        val opening = factoryOver(portsWithHeldPhone(orca)).create(RunnerId.ORCA, takesFocus = true).openGroup(group).getOrThrow().single()

        assertEquals("R5CT10ABCDE", opening.result.getOrThrow().physicalDevice)
        assertEquals(listOf("create:${task.path}", "attach:${task.path}:R5CT10ABCDE"), orca.events)
    }

    @Test
    fun `the Orca runner waits for the agent as long as the factory says`() = runTest {
        val orca = FakeOrcaClient(startsAgents = false)

        val error = factoryOver(fakeEnginePorts(orca = orca)).orca(takesFocus = true).open(config, task, codex, newSession = false).exceptionOrNull()

        assertIs<WorktreeError.OrcaAgentNotStarted>(error)
        assertEquals(1.seconds.inWholeMilliseconds, currentTime)
    }

    @Test
    fun `the Orca runner writes its command for the factory's shell`() = runTest {
        val variables = listOf(parseEnvironmentVariable("GREETING", "hello"))
        val provisioning = FakeRepositoryProvisioningSource(mapOf(repository to RepositoryProvisioning(environment = EnvironmentDeclaration(variables))))
        val git = object : ScriptedShellCommandExecutor() {
            override suspend fun respond(command: List<String>, workingDirectory: String?) =
                FakeShellCommandExecutor.success(command, "$repository/.git/worktrees/TASK-8\n$repository/.git\n")
        }

        val commands = listOf(true, false).map { isWindows ->
            val orca = FakeOrcaClient()
            val ports = fakeEnginePorts(executor = git, provisioningSource = provisioning, trust = FakeRepositoryTrust(approvesEverything = true), orca = orca)
            factoryOver(ports, isWindows).orca(takesFocus = true).open(config, task, codex, newSession = false).getOrThrow()
            orca.created.single().command
        }

        assertEquals(listOf(true, false), commands.map { "\$env:GREETING" in it })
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

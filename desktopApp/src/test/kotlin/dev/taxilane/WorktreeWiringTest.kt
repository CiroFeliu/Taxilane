package dev.taxilane

import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeComposeProjectSource
import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeHerdrAppConfigSource
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeMavenDaemonSource
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.io.HerdrConfigSource
import dev.taxilane.domain.model.ComposeAction
import dev.taxilane.domain.model.DesktopAppProvider
import dev.taxilane.domain.model.DockerComposeProvider
import dev.taxilane.domain.model.EditorId
import dev.taxilane.domain.model.EmulatorProvider
import dev.taxilane.domain.model.GradleProvider
import dev.taxilane.domain.model.HeadlessAppState
import dev.taxilane.domain.model.IosSimulatorProvider
import dev.taxilane.domain.model.MavenDaemonProcess
import dev.taxilane.domain.model.MavenProvider
import dev.taxilane.domain.model.OrcaRepo
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.OverlapSkipReason
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.TerminalId
import dev.taxilane.domain.model.XcodeProvider
import dev.taxilane.domain.usecase.worktreeComposeProjectName
import dev.taxilane.engine.fakeEnginePorts
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorktreeWiringTest {

    private val world = WiringWorld()
    private val task = world.task
    private val android = FakeAndroidSdk()
    private val simulators = FakeAppleSimulators()
    private val compose = FakeComposeProjectSource()
    private val maven = FakeMavenDaemonSource()
    private val herdrApp = FakeHerdrAppClient()
    private val orca = FakeOrcaClient(
        repos = listOf(OrcaRepo("r1", world.repository)),
        visibleWorktrees = mapOf("r1" to listOf(OrcaWorktree(task.path, createdByOrca = false))),
        psRows = listOf(OrcaWorktree(task.path, createdByOrca = false)),
    )
    private val declared = RepositoryProvisioning(
        providers = RepositoryProviders(
            gradle = GradleProvider(),
            emulator = EmulatorProvider(),
            iosSimulator = IosSimulatorProvider(),
            xcode = XcodeProvider(),
            maven = MavenProvider(),
            dockerCompose = DockerComposeProvider(),
            desktopApp = DesktopAppProvider("app"),
        ),
    )

    private fun container(source: FakeRepositoryProvisioningSource = FakeRepositoryProvisioningSource(mapOf(world.repository to declared)), herdrConfig: HerdrConfigSource? = null): AppContainer {
        val ports = fakeEnginePorts(
            executor = world.executor,
            fileManager = world.files,
            trust = FakeRepositoryTrust(approvesEverything = true),
            provisioningSource = source,
            androidSdk = android,
            appleSimulators = simulators,
            composeProjects = compose,
            mavenDaemons = maven,
            herdr = FakeHerdrClient(),
            herdrApp = herdrApp,
            herdrAppConfig = FakeHerdrAppConfigSource("/home/dev/herdr-worktrees"),
            orca = orca,
        )
        return world.container(if (herdrConfig == null) ports else ports.copy(herdrConfig = herdrConfig))
    }

    @AfterTest
    fun cleanUp() = world.close()

    @Test
    fun `every declared provider is offered in the worktrees`() = runTest {
        val worktrees = container().worktreeUseCases(world.config)

        assertTrue(worktrees.emulator.declared())
        assertTrue(worktrees.simulator.declared())
        assertTrue(worktrees.headlessApp.declared())
        assertNotNull(worktrees.gradle.provider())
        assertNotNull(worktrees.maven.provider())
        assertNotNull(worktrees.compose.provider())
        assertNotNull(worktrees.xcode.provider())
        assertTrue(worktrees.xcode.supported())
    }

    @Test
    fun `a repository without providers or with an unreadable configuration offers none`() = runTest {
        val sources = listOf(FakeRepositoryProvisioningSource(), FakeRepositoryProvisioningSource(unreadable = setOf(world.repository)))

        sources.forEach { source ->
            val worktrees = container(source).worktreeUseCases(world.config)
            assertFalse(worktrees.emulator.declared())
            assertFalse(worktrees.simulator.declared())
            assertFalse(worktrees.headlessApp.declared())
            assertNull(worktrees.gradle.provider())
            assertNull(worktrees.maven.provider())
            assertNull(worktrees.compose.provider())
            assertNull(worktrees.xcode.provider())
        }
    }

    @Test
    fun `the emulator of a worktree starts, is shown in Orca, stops and leaves its environment`() = runTest {
        val worktrees = container().worktreeUseCases(world.config)

        val started = worktrees.emulator.start(task.path).getOrThrow().device

        assertEquals(listOf(task.path to started.serial), orca.attachedEmulators)
        assertEquals(started, worktrees.emulator.readStates(listOf(task)).getOrThrow()[task.path])
        assertTrue(worktrees.readPorts(task).getOrThrow().isNotEmpty())
        assertTrue(worktrees.readEnvironment(task).getOrThrow().variables.isNotEmpty())
        assertNull(worktrees.emulator.readRelease(task.path))
        assertEquals(started.serial, worktrees.emulator.stop(task.path).getOrThrow()?.serial)
        assertEquals(emptyList(), worktrees.emulator.stopSerials(emptyList()).getOrThrow())
        assertTrue(worktrees.readPorts(task.copy(path = "/gone")).isFailure)
    }

    @Test
    fun `the simulator of a worktree starts, is shown in Orca and stops`() = runTest {
        val worktrees = container().worktreeUseCases(world.config)

        val started = worktrees.simulator.start(task.path).getOrThrow().device

        assertEquals(listOf(task.path to started.udid), orca.attachedEmulators)
        assertEquals(started, worktrees.simulator.readStates(listOf(task)).getOrThrow()[task.path])
        assertNull(worktrees.simulator.readRelease(task.path))
        worktrees.simulator.stop(task.path).getOrThrow()
        assertEquals(listOf(started.udid), simulators.shutDown)
        assertEquals(emptyList(), worktrees.simulator.orphans().getOrThrow())
        assertEquals(listOf(started.udid), worktrees.simulator.delete(listOf(started.udid)).getOrThrow())
    }

    @Test
    fun `releasing a worktree's resources stops its emulator`() = runTest {
        val worktrees = container().worktreeUseCases(world.config)
        val started = worktrees.emulator.start(task.path).getOrThrow().device

        worktrees.releaseResources.release(worktrees.releaseResources.plan(task, listOf(world.main, task)))

        assertEquals(listOf(started.serial), android.stopped)
    }

    @Test
    fun `the Compose project of a worktree is read, started and taken down`() = runTest {
        val worktrees = container().worktreeUseCases(world.config)
        val name = worktreeComposeProjectName(world.repository, task.path)

        assertEquals(name, worktrees.compose.readStates(listOf(task)).getOrThrow().getValue(task.path).project)
        assertTrue(worktrees.compose.run(task.path, ComposeAction.Up()).isSuccess)
        assertEquals(listOf(task.path), compose.runs.map { it.workingDirectory })
        worktrees.compose.down(task.path).getOrThrow()
        assertEquals(listOf(name to false), compose.downs)
    }

    @Test
    fun `the build cache and Maven's daemons are read for the project`() = runTest {
        maven.daemons = listOf(MavenDaemonProcess(51, 1L, task.path))
        val container = container()
        val worktrees = container.worktreeUseCases(world.config)

        assertFalse(worktrees.gradle.isBuildCacheEnabled())
        assertEquals(listOf(51L), worktrees.maven.listDaemons(listOf(task)).getOrThrow().map { it.process.pid })
        assertTrue(container.worktreeUseCases(world.config.copy(worktreesRoot = "")).maven.listDaemons(listOf(task)).isSuccess)
        assertTrue(worktrees.maven.stopDaemons(listOf(51L)).isSuccess)
    }

    @Test
    fun `starting points and bases come from the project's repository`() = runTest {
        val worktrees = container().worktreeUseCases(world.config)

        assertTrue(worktrees.resolveStartPoint("develop").isSuccess)
        assertTrue(worktrees.resolveFetchedStartPoint("develop").isSuccess)
        assertTrue(worktrees.resolveFetchedStartPoint("missing").isFailure)
        assertEquals("develop", worktrees.resolveBaseBranch("develop"))
        assertEquals(emptyMap(), worktrees.resolveRecordedBases().getOrThrow())
        assertEquals(setOf(world.repository, task.path), worktrees.list().getOrThrow().map { it.path }.toSet())
        assertEquals(emptyMap(), worktrees.detectAgents(listOf(task)).agents.filterValues { it.isNotEmpty() })
    }

    @Test
    fun `the overlap of the project's worktrees is read`() = runTest {
        val overlap = container().worktreeUseCases(world.config).readOverlap(listOf(task.copy(isPrunable = true))).getOrThrow()

        assertEquals(emptyList(), overlap.files)
        assertEquals(listOf(task.path to OverlapSkipReason.PRUNABLE), overlap.skipped.map { it.path to it.reason })
    }

    @Test
    fun `a worktree opens in every tool through its own launcher`() = runTest {
        val worktrees = container().worktreeUseCases(world.config)
        val before = world.git.calls.size

        worktrees.tools.openInEditor(task.path, EditorId.VS_CODE)
        worktrees.tools.openInTerminal(task.path, TerminalId.TERMINAL, world.config.agentLaunchConfig)
        worktrees.tools.openFolder(task.path)
        worktrees.tools.openInClaudeDesktop(task.path)

        val commands = world.git.calls.drop(before).map { it.first.joinToString(" ") }
        assertTrue(commands.any { "osascript" in it }, "$commands")
        assertTrue(commands.any { it == "open ${task.path}" }, "$commands")
        assertTrue(commands.any { "claude" in it }, "$commands")
    }

    @Test
    fun `the runners open a worktree and say where theirs live`() = runTest {
        val worktrees = container().worktreeUseCases(world.config)
        val agent = world.config.agentLaunchConfig

        assertTrue(worktrees.herdr.open(task, agent).isSuccess)
        assertTrue(worktrees.herdr.focusAgent("p1").isSuccess)
        assertEquals("/home/dev/.herdr/worktrees", worktrees.herdr.worktreesRoot())
        assertTrue(worktrees.orca.open(task, agent).isSuccess)
        assertEquals(emptySet(), worktrees.orca.withTerminals(listOf("/elsewhere")))
        assertTrue(worktrees.herdrApp.open(task, agent, null).isSuccess)
        assertEquals(setOf(task.path), worktrees.herdrApp.withHolders(listOf(task.path)))
        assertEquals("/home/dev/herdr-worktrees", worktrees.herdrApp.folder()?.worktreesRoot)
    }

    @Test
    fun `an unreadable Herdr configuration has no worktrees folder`() = runTest {
        val broken = object : HerdrConfigSource {
            override fun configPath(): String = "/config.toml"

            override fun worktreesRoot(): String = error("malformed")
        }

        assertNull(container(herdrConfig = broken).worktreeUseCases(world.config).herdr.worktreesRoot())
    }

    @Test
    fun `a headless app that isn't running reads as stopped and stops without failing`() = runTest {
        val source = FakeRepositoryProvisioningSource(mapOf(world.repository to declared, task.path to declared))
        val worktrees = container(source).worktreeUseCases(world.config)

        assertEquals(HeadlessAppState.STOPPED, worktrees.headlessApp.read(task.path).getOrThrow()?.state)
        assertFalse(worktrees.headlessApp.stop(task.path).getOrThrow().wasRunning)
    }

    @Test
    fun `the launch command is copied to the clipboard and the chosen agent remembered`() = runTest {
        val container = container()
        val codex = world.config.agentLaunchConfig.copy(agentCommand = "codex")
        val worktrees = container.worktreeUseCases(world.config.copy(additionalAgents = listOf(codex)))

        assertTrue(worktrees.copyLaunchCommand(task.path, codex).isSuccess)
        assertTrue(world.clipboard.writtenText.single().contains("codex"))
        assertTrue(worktrees.agents.hasChoice)
        assertFalse(container.worktreeUseCases(world.config).agents.hasChoice)
        worktrees.agents.choose(task.path, codex)
        assertEquals(codex, container().worktreeUseCases(world.config.copy(additionalAgents = listOf(codex))).agents.agentFor(task.path))
    }
}

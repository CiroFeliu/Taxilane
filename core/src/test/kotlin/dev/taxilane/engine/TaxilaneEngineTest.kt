package dev.taxilane.engine

import java.io.IOException
import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.model.EmulatorProvider
import dev.taxilane.domain.model.EmulatorState
import dev.taxilane.domain.model.OwnedAvd
import dev.taxilane.domain.usecase.RunningOrphans
import dev.taxilane.domain.model.ProvisioningState
import dev.taxilane.domain.model.ProcessIdentity
import dev.taxilane.domain.model.DiagnosticKind
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.io.HerdrAppWorktreeStore
import dev.taxilane.domain.FakeProcessLiveness
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.HerdrAppWorktrees
import dev.taxilane.domain.model.canonicalPath
import dev.taxilane.domain.FakeHerdrAppConfigSource
import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeProvisioningRecordStore
import dev.taxilane.domain.FakeHerdrAppWorktreeStore
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.FakeBuildTurnStore
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeForegroundCommandRunner
import dev.taxilane.domain.FakeGitHubClient
import dev.taxilane.domain.FakeRepositoryApproval
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.io.EnginePorts
import dev.taxilane.domain.io.ApprovalDecision
import dev.taxilane.domain.io.RepositoryApproval
import dev.taxilane.domain.model.CustomPoolFailure
import dev.taxilane.domain.model.DesktopAppProvider
import dev.taxilane.domain.model.Divergence
import dev.taxilane.domain.model.GradleProvider
import dev.taxilane.domain.model.MainBranch
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.WorktreeStatus
import dev.taxilane.domain.usecase.MergeLookup
import dev.taxilane.domain.usecase.WorktreeEnvironmentCache
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TaxilaneEngineTest {

    private val repository = "/home/dev/projects/main-repo"
    private val common = "$repository/.git"
    private val task = "/home/dev/projects/worktrees/TASK-123"
    private val admin = "$common/worktrees/TASK-123"
    private val config = ProjectConfig(repository, "/home/dev/projects/worktrees", emptyList())

    private val gitExecutor = object : ScriptedShellCommandExecutor() {
        val commands = mutableListOf<List<String>>()

        override suspend fun respond(command: List<String>, workingDirectory: String?) =
            FakeShellCommandExecutor.success(command, stdoutFor(command)).also { commands += command }

        private fun stdoutFor(command: List<String>) =
            if ("--is-bare-repository" in command) "$common\nfalse\n" else "$admin\n$common\n"
    }

    private fun provisioning(providers: RepositoryProviders) = FakeRepositoryProvisioningSource(
        mapOf(repository to RepositoryProvisioning(providers = providers), task to RepositoryProvisioning(providers = providers)),
    )

    @Test
    fun `an orphaned AVD is told from the one a listed worktree's emulator still runs`() = runTest {
        val gone = "/home/dev/projects/worktrees/TASK-1"
        val sdk = FakeAndroidSdk(states = mutableMapOf("emulator-5556" to EmulatorState.RUNNING))
        val copy = sdk.cloneAvd("Pixel", repository, gone)
        sdk.runningAvds["emulator-5556"] = copy
        val store = FakeEnvironmentStateStore()
        val git = object : ScriptedShellCommandExecutor() {
            override suspend fun respond(command: List<String>, workingDirectory: String?) =
                FakeShellCommandExecutor.success(command, if ("list" in command) "worktree $repository\nbranch refs/heads/main\n\nworktree $task\nbranch refs/heads/x\n" else "$admin\n$common\n")
        }
        val engine = fakeEngine(
            fakeEnginePorts(
                executor = git,
                fileManager = InMemoryFileManager().apply { writeText("$repository/README.md", "") },
                projectRepository = FakeProjectRepository(listOf(Project("p", "Main repo", config))),
                provisioningSource = provisioning(RepositoryProviders(emulator = EmulatorProvider())),
                environmentStateStore = store,
                androidSdk = sdk,
            ),
        )
        val orphans = engine.deleteOrphanedAvds.orphans(config).getOrThrow()
        assertEquals(listOf(OwnedAvd(copy, gone)), orphans)
        assertEquals(RunningOrphans(abandoned = mapOf("emulator-5556" to copy)), engine.deleteOrphanedAvds.running(config, orphans).getOrThrow())

        store.portsByAdminDirectory[admin] = mapOf("emulator" to 5556)

        assertEquals(RunningOrphans(inUse = mapOf("emulator-5556" to copy)), engine.deleteOrphanedAvds.running(config, orphans).getOrThrow())
    }

    @Test
    fun `the engine tells a Mac host from the DerivedData source`() {
        assertTrue(fakeEngine(fakeEnginePorts(derivedData = FakeDerivedDataSource(supported = true))).isMac)
        assertFalse(fakeEngine(fakeEnginePorts(derivedData = FakeDerivedDataSource(supported = false))).isMac)
    }

    @Test
    fun `the default options pause for real and keep no environment cache`() = runTest {
        val options = EngineOptions(reportDiagnostic = {})

        options.pauseWhileWaiting(Duration.ZERO)
        options.pauseWhileStartingApp(0)

        assertNull(options.environmentCache)
        assertTrue(Duration.between(options.clock(), Instant.now()).abs() < Duration.ofMinutes(1))
    }

    @Test
    fun `resolving an environment uses the trusted repository's providers and the given cache`() = runTest {
        val cache = WorktreeEnvironmentCache { "gitdir: $admin" }
        val engine = TaxilaneEngine(
            fakeEnginePorts(
                executor = gitExecutor,
                provisioningSource = provisioning(RepositoryProviders(gradle = GradleProvider(daemonMaxHeap = "2g"))),
                trust = FakeRepositoryTrust(approvesEverything = true),
            ),
            fakeEngineOptions(environmentCache = cache),
        )

        engine.resolveEnvironment(repository, task, reserve = false).getOrThrow()
        engine.resolveEnvironment(repository, task, reserve = false).getOrThrow()

        assertEquals(1, gitExecutor.commands.count { it.take(2) == listOf("git", "rev-parse") })
    }

    @Test
    fun `the headless app of a worktree is looked up under its Git admin directory`() = runTest {
        val engine = fakeEngine(
            fakeEnginePorts(
                executor = gitExecutor,
                provisioningSource = provisioning(RepositoryProviders(desktopApp = DesktopAppProvider(":desktopApp"))),
            ),
        )

        assertTrue(engine.readHeadlessApp(task).isSuccess)
        assertTrue(gitExecutor.commands.isNotEmpty())
    }

    @Test
    fun `every engine of a project shares what GitHub was asked`() = runTest {
        val gitHub = FakeGitHubClient(merged = { null })
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.success(it, if (it[1] == "rev-parse") "a\nb\n" else "origin\n") }
        val engine = fakeEngine(fakeEnginePorts(executor = executor, gitHub = gitHub))
        val lookup = MergeLookup(Worktree(task, "feature/TASK-123"), WorktreeStatus(0, null, Divergence(1, 1), null), MainBranch("develop", "develop"), null)

        repeat(2) { assertFalse(engine.project(config).recordMergedPullRequest(lookup).getOrThrow()) }

        assertEquals(1, gitHub.mergedLookups.size)
    }

    private fun holdingAPhone(devices: dev.taxilane.domain.FakePhysicalDevices, executor: ScriptedShellCommandExecutor, projects: dev.taxilane.domain.io.ProjectRepository) =
        fakeEngine(
            fakeEnginePorts(
                executor = executor,
                projectRepository = projects,
                physicalDevices = listOf(devices),
                deviceLeases = dev.taxilane.domain.FakePhysicalDeviceLeaseStore(
                    dev.taxilane.domain.model.DeviceLeases(
                        listOf(dev.taxilane.domain.model.PhysicalDeviceLease("android:R5CT10ABCDE", dev.taxilane.domain.model.DevicePlatform.ANDROID, admin, task, 0, 0)),
                    ),
                ),
            ),
        )

    @Test
    fun `physical devices are looked for in the worktree, its repository and, as a last resort, the registered projects`() = runTest {
        val devices = dev.taxilane.domain.FakePhysicalDevices()
        val other = "/home/dev/projects/other-repo"
        val projects = FakeProjectRepository(listOf(Project("other", "other", config.copy(baseRepositoryPath = other))))
        val engine = holdingAPhone(devices, gitExecutor, projects)

        engine.physicalDeviceLedger.connectedAndroidSerial(task)

        assertEquals(listOf(listOf(task, engine.resolveRepository(task).getOrThrow())), devices.asked)
        assertEquals(listOf(listOf(task, other)), devices.lastResorts)
    }

    @Test
    fun `physical devices are still read when the catalog can't be read and the worktree's repository can't be resolved`() = runTest {
        val devices = dev.taxilane.domain.FakePhysicalDevices()
        val unresolved = object : ScriptedShellCommandExecutor() {
            override suspend fun respond(command: List<String>, workingDirectory: String?) =
                if ("--is-bare-repository" in command) FakeShellCommandExecutor.failure(command) else FakeShellCommandExecutor.success(command, "$admin\n$common\n")
        }
        val unreadable = object : dev.taxilane.domain.io.ProjectRepository by FakeProjectRepository() {
            override fun list(): List<Project> = error("unreadable catalog")
        }

        holdingAPhone(devices, unresolved, unreadable).physicalDeviceLedger.connectedAndroidSerial(task)

        assertEquals(listOf(listOf(task)), devices.asked)
        assertEquals(listOf(listOf(task)), devices.lastResorts)
    }

    @Test
    fun `the desktop turn and physical devices start empty`() = runTest {
        val engine = fakeEngine(fakeEnginePorts(executor = gitExecutor))

        assertTrue(engine.readDesktopTurn().isSuccess)
        assertTrue(engine.readPhysicalDevices(emptyList()).isSuccess)
    }

    @Test
    fun `custom pools resolve the worktree's repository and start empty`() = runTest {
        val engine = fakeEngine(fakeEnginePorts(executor = gitExecutor))

        assertIs<CustomPoolFailure>(engine.acquireCustomPool(task, "db").exceptionOrNull())
        assertFalse(gitExecutor.commands.any { it.take(2) == listOf("git", "config") })
        assertEquals(emptyList(), engine.customPoolLedger.variablesFor(task))
        assertEquals(emptyList(), engine.readCustomPools(repository).getOrThrow())
        assertEquals(emptyList(), engine.releaseCustomPool.onWorktreeRemoved(task))
    }

    @Test
    fun `a build runs in a slot of the build turn and gives it back`() = runTest {
        val runner = FakeForegroundCommandRunner(exitCode = 0)
        val slots = FakeBuildTurnStore()
        val engine = fakeEngine(fakeEnginePorts(executor = gitExecutor, buildTurns = slots, foregroundCommands = runner))

        val run = engine.runInBuildTurn("/home/dev/projects/main-repo", "/home/dev/projects/main-repo", listOf("./gradlew", "test")).getOrThrow()

        assertEquals(0, run.exitCode)
        assertEquals(listOf("./gradlew", "test"), runner.runs.single().first)
        assertTrue(slots.slots.isEmpty())
        assertTrue(engine.readBuildTurn().getOrThrow().running.isEmpty())
    }

    @Test
    fun `a project's use cases check its base repository before listing`() = runTest {
        val listed = fakeEngine(fakeEnginePorts(fileManager = FakeFileManager())).project(config).listWorktrees()

        assertIs<WorktreeError.BaseRepositoryNotFound>(listed.exceptionOrNull())
    }

    @Test
    fun `a project's creation asks the given approval`() = runTest {
        val approval = FakeRepositoryApproval(ApprovalDecision.SKIP)
        val project = fakeEngine(fakeEnginePorts()).project(config)

        assertSame(config, project.config)
        project.create(approval)
        project.createFromBranch(approval)
        project.provision(approval)
        fakeEngine(fakeEnginePorts()).createGroup(approval)
    }

    private val herdrCheckout = "/home/dev/.herdr/worktrees/main-repo/feature-login"

    private fun herdrAppEngine(records: FakeProvisioningRecordStore, store: HerdrAppWorktreeStore, reportDiagnostic: (DiagnosticEntry) -> Unit = {}): TaxilaneEngine {
        val files = InMemoryFileManager().also {
            it.createDirectory(herdrCheckout)
            it.writeText("$herdrCheckout/.git", "gitdir: $common/worktrees/feature-login\n")
        }
        val executor = FakeShellCommandExecutor { command ->
            val stdout = when {
                "--git-common-dir" in command -> "$common\nfalse\n"
                command.take(3) == listOf("git", "worktree", "list") ->
                    "worktree $repository\nHEAD abc\nbranch refs/heads/main\n\nworktree $herdrCheckout\nHEAD def\nbranch refs/heads/feature/login\n\n"
                else -> "feature/login\n"
            }
            FakeShellCommandExecutor.success(command, stdout)
        }
        val ports = fakeEnginePorts(
            executor = executor,
            fileManager = files,
            projectRepository = FakeProjectRepository(listOf(Project("p1", "main-repo", config))),
            provisioningRecords = records,
        ).copy(herdrApp = FakeHerdrAppClient(), herdrAppConfig = FakeHerdrAppConfigSource(), herdrAppWorktrees = store)
        return TaxilaneEngine(ports, fakeEngineOptions(clock = { Instant.parse("2026-12-10T12:00:00Z") }, reportDiagnostic = reportDiagnostic))
    }

    private fun pendingHerdrCheckout() =
        FakeHerdrAppWorktreeStore(HerdrAppWorktrees("/home/dev/.herdr/worktrees", emptyList(), listOf(herdrCheckout), emptyList()))

    @Test
    fun `the engine provisions a checkout the Herdr app made and records Taxilane's removals`() = runTest {
        val store = pendingHerdrCheckout()
        val records = FakeProvisioningRecordStore()
        val engine = herdrAppEngine(records, store)

        val sync = engine.syncHerdrAppWorktrees().getOrThrow()
        engine.closeHerdrAppSpaces.beforeRemoving(herdrCheckout)

        assertEquals(listOf(herdrCheckout), sync.provisioned, sync.failures.joinToString { it.error.toString() })
        assertTrue(records.isProvisioned(herdrCheckout))
        assertEquals(listOf(canonicalPath(herdrCheckout)), store.state.removedByTaxilane.map { it.path })
    }

    @Test
    fun `the Herdr app sync provisions a checkout whose earlier provisioning failed partway`() = runTest {
        val records = FakeProvisioningRecordStore().also { it.failWrites = true }
        val engine = herdrAppEngine(records, pendingHerdrCheckout())

        val failed = engine.project(config).provision(RepositoryApproval.SKIP)(herdrCheckout)
        records.failWrites = false
        val sync = engine.syncHerdrAppWorktrees().getOrThrow()

        assertIs<WorktreeError.SecretCopyFailed>(failed.exceptionOrNull())
        assertEquals(listOf(herdrCheckout), sync.provisioned, sync.failures.joinToString { it.error.toString() })
        assertTrue(records.isProvisioned(herdrCheckout))
    }

    @Test
    fun `the Herdr app sync completes a provisioning whose process was killed midway`() = runTest {
        val liveness = FakeProcessLiveness()
        val records = FakeProvisioningRecordStore(liveness = liveness).also {
            it.failWrites = true
            it.failClears = true
        }
        val engine = herdrAppEngine(records, pendingHerdrCheckout())
        engine.project(config).provision(RepositoryApproval.SKIP)(herdrCheckout)
        records.failWrites = false
        records.failClears = false
        assertEquals(ProvisioningState.IN_PROGRESS, records.provisioningState(herdrCheckout))
        liveness.dead += liveness.currentProcess
        liveness.currentProcess = ProcessIdentity(2000, 2)

        val sync = engine.syncHerdrAppWorktrees().getOrThrow()

        assertEquals(listOf(herdrCheckout), sync.provisioned)
        assertTrue(records.isProvisioned(herdrCheckout))
    }

    @Test
    fun `a removal the engine can't record is reported as a diagnostic`() {
        val unwritable = object : HerdrAppWorktreeStore {
            override fun read(): HerdrAppWorktrees = HerdrAppWorktrees.EMPTY
            override fun update(transform: (HerdrAppWorktrees) -> HerdrAppWorktrees): Unit = throw IOException("disk full")
        }
        val reported = mutableListOf<DiagnosticEntry>()

        herdrAppEngine(FakeProvisioningRecordStore(), unwritable, reported::add).closeHerdrAppSpaces.beforeRemoving(herdrCheckout)

        val entry = reported.single()
        assertEquals(DiagnosticKind.BACKGROUND_TASK, entry.kind)
        assertEquals(
            "couldn't record that Taxilane removed $herdrCheckout, so its merged branch may be deleted as if the Herdr app had removed it: disk full",
            entry.message,
        )
    }

    @Test
    fun `a removal that can't be recorded isn't reported when the Herdr app has nothing to do with it`() {
        val unwritable = object : HerdrAppWorktreeStore {
            override fun read(): HerdrAppWorktrees = HerdrAppWorktrees.EMPTY
            override fun update(transform: (HerdrAppWorktrees) -> HerdrAppWorktrees): Unit = throw IOException("read-only home")
        }
        val reported = mutableListOf<DiagnosticEntry>()
        fun remove(path: String, app: FakeHerdrAppClient, root: String?) {
            val ports = fakeEnginePorts().copy(herdrApp = app, herdrAppConfig = FakeHerdrAppConfigSource(root), herdrAppWorktrees = unwritable)
            TaxilaneEngine(ports, fakeEngineOptions(reportDiagnostic = reported::add)).closeHerdrAppSpaces.beforeRemoving(path)
        }

        remove("/home/dev/projects/main-repo-worktrees/TASK-1", FakeHerdrAppClient(), "/home/dev/.herdr/worktrees")
        remove(herdrCheckout, FakeHerdrAppClient(installed = false), "/home/dev/.herdr/worktrees")
        remove(herdrCheckout, FakeHerdrAppClient(), null)

        assertEquals(emptyList(), reported)
    }
}

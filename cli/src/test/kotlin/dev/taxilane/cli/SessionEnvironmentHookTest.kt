package dev.taxilane.cli

import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeHerdrConfigSource
import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.FakeMachineCapacity
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.FakeResourceLimitsRepository
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.io.NotificationSetup
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.model.CapacityProfile
import dev.taxilane.domain.model.CustomPool
import dev.taxilane.domain.model.CustomPoolVariable
import dev.taxilane.domain.model.EMULATOR_PORT_KEY
import dev.taxilane.domain.model.EmulatorProvider
import dev.taxilane.domain.model.EnvironmentDeclaration
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.IOS_SIMULATOR_KEY
import dev.taxilane.domain.model.IosSimulatorProvider
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.model.SimulatorDevice
import dev.taxilane.domain.model.SimulatorState
import dev.taxilane.domain.model.parseEnvironmentVariable
import dev.taxilane.domain.model.parsePoolTemplate
import dev.taxilane.engine.TaxilaneEngine
import dev.taxilane.infrastructure.HostNotificationSetup
import dev.taxilane.infrastructure.OwnProcess
import dev.taxilane.infrastructure.SystemHostEnvironment
import dev.taxilane.infrastructure.TaxilaneFiles
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionEnvironmentHookTest {

    private val base = "/home/dev/projects/main-repo"
    private val linked = "/home/dev/projects/worktrees/TASK-123"
    private val common = "$base/.git"
    private val admin = "$common/worktrees/TASK-123"
    private val live = File(admin, "taxilane-session.sh").path
    private val state = File(admin, "taxilane-env.json").path
    private val envFile = Files.createTempFile("claude-env", ".sh")
    private val out = StringBuilder()
    private val err = StringBuilder()
    private val store = FakeEnvironmentStateStore()
    private val files = InMemoryFileManager().apply {
        createDirectory(base)
        createDirectory(linked)
        createDirectory(admin)
    }

    private val porcelain = """
        worktree $base
        HEAD 1111111111111111111111111111111111111111
        branch refs/heads/main

        worktree $linked
        HEAD 2222222222222222222222222222222222222222
        branch refs/heads/feature/TASK-123
    """.trimIndent()

    private val executor = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
            val inLinked = workingDirectory?.startsWith(linked) == true
            val stdout = when {
                "--git-dir" in command -> if (inLinked) "$admin\n$common\n" else "$common\n$common\n"
                "--git-common-dir" in command -> "$common\n"
                "--show-toplevel" in command -> if (inLinked) "$linked\n" else "$base\n"
                command.take(3) == listOf("git", "worktree", "list") -> porcelain
                else -> ""
            }
            val outside = workingDirectory?.startsWith("/home/dev/projects") != true
            return CommandResult(command, if (outside) 128 else 0, stdout, if (outside) "not a git repository" else "")
        }
    }

    @AfterTest
    fun cleanUp() {
        Files.deleteIfExists(envFile)
    }

    private fun provisioning(provisioning: RepositoryProvisioning) =
        FakeRepositoryProvisioningSource(byRepository = mapOf(base to provisioning))

    private val emulator = RepositoryProvisioning(providers = RepositoryProviders(emulator = EmulatorProvider()))

    private fun cli(
        source: RepositoryProvisioningSource,
        input: String = """{"cwd": "$linked"}""",
        simulators: FakeAppleSimulators = FakeAppleSimulators(),
        variables: Map<String, String> = emptyMap(),
        notificationSetup: NotificationSetup? = null,
    ): TaxilaneCli {
        val environment = hostEnvironment(variables = mapOf("CLAUDE_ENV_FILE" to envFile.toString()) + variables)
        return TaxilaneCli(
            engine = TaxilaneEngine(
                cliEnginePorts(
                    executor = executor,
                    fileManager = files,
                    projectRepository = FakeProjectRepository(listOf(Project("main-repo", "main-repo", ProjectConfig(base, "/home/dev/projects/worktrees", emptyList())))),
                    provisioningSource = source,
                    gradleDaemons = FakeGradleDaemonSource(),
                    gradleUserHome = "/home/dev/.gradle",
                    environmentStateStore = store,
                    portProbe = FakePortProbe(),
                    androidSdk = FakeAndroidSdk(),
                    appleSimulators = simulators,
                    kmpTestWiring = FakeKmpTestWiring(),
                    resourceLimits = FakeResourceLimitsRepository(ResourceSettings(CapacityProfile.PER_WORKTREE)),
                    machineCapacity = FakeMachineCapacity(),
                    derivedData = FakeDerivedDataSource(),
                    herdrConfig = FakeHerdrConfigSource(),
                    orca = FakeOrcaClient(installed = false),
                    workingDirectory = linked,
                    environment = environment,
                    trust = FakeRepositoryTrust(approvesEverything = true),
                    physicalDevices = emptyList(),
                ),
            ),
            workingDirectory = linked,
            out = out,
            err = err,
            readInput = { input },
            canonicalPath = { it.trimEnd('/') },
            environment = environment,
            notificationSetup = notificationSetup,
            agentProcessId = { null },
        )
    }

    private val simulatorRepository = RepositoryProvisioning(providers = RepositoryProviders(iosSimulator = IosSimulatorProvider()))

    private fun lease(name: String): String = Path.of("/home/dev/.taxilane", name).toString()

    private fun values(): String = files.readText(live).orEmpty().substringAfter("else\n").removeSuffix("fi\n")

    private fun sessionStart(source: RepositoryProvisioningSource): Int = cli(source).run(listOf("hook", "session-start"))

    @Test
    fun `session-start delivers the environment and the rules when its background command can't start`() {
        val home = Files.createTempDirectory("session-start-home").toFile()
        val process = OwnProcess(appLauncher = File(home, "gone/Taxilane").path, javaHome = home.path, classPath = "")
        val host = HostNotificationSetup(SystemHostEnvironment(HostOs.current(), emptyMap(), home.path, loginShell = null), TaxilaneFiles(home.path), executor, process)
        val input = """{"session_id": "963d9441", "cwd": "$linked"}"""
        val source = provisioning(RepositoryProvisioning(environment = EnvironmentDeclaration(listOf(parseEnvironmentVariable("PORT", "\${port}")))))

        val exitCode = cli(source, input, variables = mapOf("HERDR_ENV" to "1", "HERDR_PANE_ID" to "w1:p2"), notificationSetup = host).run(listOf("hook", "session-start"))

        val logged = File(home, ".taxilane/logs/diagnostics.log").readText()
        home.deleteRecursively()
        assertEquals(0, exitCode, err.toString())
        assertTrue("taxilane hook herdr-state" in logged, logged)
        assertEquals("export PORT='20000'\n", envFile.readText())
        assertTrue(out.startsWith("Taxilane environment of worktree TASK-123: PORT\n"), out.toString())
        assertTrue("taxilane guide" in out, out.toString())
        assertEquals("", err.toString())
    }

    private fun refresh(source: RepositoryProvisioningSource, path: String = linked): Int = cli(source).run(listOf("hook", "session-env", path))

    @Test
    fun `a session started before its emulator gets the serial after the emulator is acquired`() {
        assertEquals(0, sessionStart(provisioning(emulator)), err.toString())
        val line = envFile.readText()
        assertTrue("hook session-env '$linked'" in line, line)
        assertTrue("'$live'" in line, line)
        assertFalse("export" in line, line)

        store.writePorts(admin, mapOf(EMULATOR_PORT_KEY to 5556))
        out.clear()

        assertEquals(0, refresh(provisioning(emulator)), err.toString())
        assertEquals("", out.toString())
        assertEquals(LIVE_DEVICE_NAMES + "export ANDROID_SERIAL='emulator-5556'\n", values())
    }

    @Test
    fun `a session start in an emulator worktree with no device prints no variables line`() {
        sessionStart(provisioning(emulator))

        assertFalse(out.contains("Taxilane environment of worktree"), out.toString())
    }

    @Test
    fun `the live file watches the worktree's state and the machine's lease files`() {
        files.writeText(state, "{}")

        refresh(provisioning(emulator))

        val content = files.readText(live).orEmpty()
        assertTrue("[ ! -e '$state' ] || [ '$state' -nt '$live' ]" in content, content)
        assertTrue("[ -e '${lease("device-leases.json")}' ]" in content, content)
        assertTrue("[ -e '${lease("pool-leases.json")}' ]" in content, content)
        assertTrue("'taxilane' hook session-env '$linked' >/dev/null 2>&1\n. '$live'\n" in content, content)
    }

    @Test
    fun `the live file is stamped a second before the refresh started`() {
        val before = System.currentTimeMillis()

        refresh(provisioning(emulator))

        val stamp = checkNotNull(files.lastModifiedMillis(live))
        assertTrue(stamp < before && stamp >= before - 2_000, "$stamp, $before")
    }

    @Test
    fun `a new session drops the live file of an earlier one`() {
        files.writeText(live, "export API_URL='old'\n")

        sessionStart(provisioning(emulator))

        assertNull(files.readText(live))
    }

    @Test
    fun `device variables held at session start go only through the live line`() {
        store.writePorts(admin, mapOf(EMULATOR_PORT_KEY to 5554))
        val source = provisioning(emulator.copy(environment = EnvironmentDeclaration(listOf(parseEnvironmentVariable("PORT", "\${port}")))))

        sessionStart(source)

        val written = envFile.readText()
        assertTrue(written.startsWith("export PORT='20000'\nif "), written)
        assertFalse("ANDROID_SERIAL" in written, written)
        assertTrue(out.startsWith("Taxilane environment of worktree TASK-123: "), out.toString())
    }

    @Test
    fun `a repository without device providers or pools writes no live line`() {
        val source = provisioning(RepositoryProvisioning(environment = EnvironmentDeclaration(listOf(parseEnvironmentVariable("PORT", "\${port}")))))

        sessionStart(source)

        assertEquals("export PORT='20000'\n", envFile.readText())
    }

    @Test
    fun `a repository without anything to deliver writes nothing`() {
        sessionStart(provisioning(RepositoryProvisioning()))

        assertEquals("", envFile.readText())
    }

    @Test
    fun `a released emulator is only unset`() {
        store.writePorts(admin, mapOf(EMULATOR_PORT_KEY to 5554))
        refresh(provisioning(emulator))
        store.release(admin, EMULATOR_PORT_KEY)

        refresh(provisioning(emulator))

        assertEquals(LIVE_DEVICE_NAMES, values())
    }

    @Test
    fun `a declared serial wins over the acquired one`() {
        store.writePorts(admin, mapOf(EMULATOR_PORT_KEY to 5556))
        val source = provisioning(emulator.copy(environment = EnvironmentDeclaration(listOf(parseEnvironmentVariable("ANDROID_SERIAL", "emulator-5600")))))

        refresh(source)

        assertEquals(LIVE_DEVICE_NAMES + "export ANDROID_SERIAL='emulator-5600'\n", values())
    }

    @Test
    fun `the simulator's UDID reaches the live file`() {
        store.writeResources(admin, mapOf(IOS_SIMULATOR_KEY to "UDID-1"))
        val simulators = FakeAppleSimulators().apply { devicesByUdid["UDID-1"] = SimulatorDevice("UDID-1", "TASK-123", SimulatorState.SHUTDOWN) }

        assertEquals(0, cli(provisioning(simulatorRepository), simulators = simulators).run(listOf("hook", "session-env", linked)), err.toString())

        val content = values()
        assertTrue(content.startsWith("unset IOS_SIMULATOR_UDID SHOGUN_ANDROID_DEVICE_SERIAL"), content)
        assertTrue(content.endsWith("export IOS_SIMULATOR_UDID='UDID-1'\n"), content)
    }

    @Test
    fun `a recorded simulator that no longer exists isn't exported`() {
        store.writeResources(admin, mapOf(IOS_SIMULATOR_KEY to "UDID-1"))

        assertEquals(0, cli(provisioning(simulatorRepository)).run(listOf("hook", "session-env", linked)), err.toString())

        assertTrue("IOS_SIMULATOR_UDID=" !in values(), values())
    }

    @Test
    fun `a declared UDID is exported without listing simulators`() {
        store.writeResources(admin, mapOf(IOS_SIMULATOR_KEY to "UDID-1"))
        val simulators = FakeAppleSimulators()
        val declared = simulatorRepository.copy(environment = EnvironmentDeclaration(listOf(parseEnvironmentVariable("IOS_SIMULATOR_UDID", "UDID-9"))))

        assertEquals(0, cli(provisioning(declared), simulators = simulators).run(listOf("hook", "session-env", linked)), err.toString())

        assertTrue(values().endsWith("export IOS_SIMULATOR_UDID='UDID-9'\n"), values())
        assertEquals(0, simulators.calls)
    }

    @Test
    fun `only acquisition names reach the live file`() {
        store.writePorts(admin, mapOf(EMULATOR_PORT_KEY to 5556))
        val source = provisioning(emulator.copy(environment = EnvironmentDeclaration(listOf(parseEnvironmentVariable("API_URL", "http://api")))))

        refresh(source)

        assertTrue("API_URL" !in files.readText(live).orEmpty(), files.readText(live))
    }

    @Test
    fun `custom pool variables are unset until a slot is held`() {
        val pool = CustomPool("db", 2, listOf(parsePoolTemplate("claim")), variables = listOf(CustomPoolVariable("DB_NAME", parsePoolTemplate("db"))))

        refresh(provisioning(RepositoryProvisioning(pools = listOf(pool))))

        assertTrue(values().startsWith("unset DB_NAME SHOGUN_ANDROID_DEVICE_SERIAL"), values())
    }

    @Test
    fun `the refresh never writes in the working tree`() {
        refresh(provisioning(emulator))

        assertEquals(emptyList(), files.listNames(linked))
    }

    @Test
    fun `the refresh fails in one line outside a repository`() {
        assertEquals(1, refresh(provisioning(emulator), "/tmp/elsewhere"))

        assertEquals(1, err.lines().count { it.isNotBlank() }, err.toString())
        assertTrue(err.startsWith("taxilane: "), err.toString())
    }

    @Test
    fun `an existing environment file keeps its content`() {
        envFile.writeText("export OTHER='1'\n")

        sessionStart(provisioning(emulator))

        assertTrue(envFile.readText().startsWith("export OTHER='1'\nif "), envFile.readText())
    }

    private companion object {
        const val LIVE_DEVICE_NAMES =
            "unset ANDROID_SERIAL SHOGUN_ANDROID_DEVICE_SERIAL SHOGUN_IOS_DEVICE_UDID TAXILANE_ANDROID_DEVICE_SERIAL TAXILANE_IOS_DEVICE_UDID\n"
    }
}

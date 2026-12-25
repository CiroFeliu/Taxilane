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
import dev.taxilane.domain.FakeResourceLimitsRepository
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.io.HotMcpLaunchReader
import dev.taxilane.domain.model.DesktopAppProvider
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.engine.TaxilaneEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class McpCommandsTest {

    private val worktree = "/home/dev/projects/worktrees/TASK-123"
    private val java = "/home/dev/.gradle/jdks/jdk-21/bin/java"
    private val jar = "/home/dev/.gradle/caches/hot-reload-mcp-1.3.0.jar"
    private val out = StringBuilder()
    private val err = StringBuilder()
    private val files = InMemoryFileManager().apply {
        writeText(java, "")
        writeText(jar, "")
    }

    private val executor = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult =
            if ("--show-toplevel" in command && workingDirectory == worktree) CommandResult(command, 0, "$worktree\n", "")
            else CommandResult(command, 128, "", "not a git repository")
    }

    private val reader = object : HotMcpLaunchReader {
        override val fingerprint = "reader"
        val modules = mutableListOf<String>()

        override suspend fun read(worktreePath: String, module: String, outputFile: String) {
            modules += module
            files.writeText(
                outputFile,
                """{"javaExecutable":"$java","classpath":["$jar"],"mainClass":"Main","jvmArguments":[],"buildFiles":[],"buildLogicFolders":[]}""",
            )
        }
    }

    private fun cli(workingDirectory: String = worktree, declared: Boolean = true, launchReader: HotMcpLaunchReader = reader): TaxilaneCli {
        val environment = hostEnvironment()
        val provisioning = FakeRepositoryProvisioningSource(
            mapOf(worktree to RepositoryProvisioning(providers = RepositoryProviders(desktopApp = DesktopAppProvider(":desktopApp").takeIf { declared }))),
        )
        val ports = cliEnginePorts(
            executor = executor,
            fileManager = files,
            projectRepository = FakeProjectRepository(emptyList()),
            provisioningSource = provisioning,
            gradleDaemons = FakeGradleDaemonSource(),
            gradleUserHome = "/home/dev/.gradle",
            environmentStateStore = FakeEnvironmentStateStore(),
            portProbe = FakePortProbe(),
            androidSdk = FakeAndroidSdk(),
            appleSimulators = FakeAppleSimulators(),
            kmpTestWiring = FakeKmpTestWiring(),
            resourceLimits = FakeResourceLimitsRepository(),
            machineCapacity = FakeMachineCapacity(),
            derivedData = FakeDerivedDataSource(),
            herdrConfig = FakeHerdrConfigSource(),
            orca = FakeOrcaClient(installed = false),
            workingDirectory = workingDirectory,
            environment = environment,
        ).copy(hotMcpLaunchReader = launchReader)
        return TaxilaneCli(TaxilaneEngine(ports), workingDirectory, out, err, environment = environment)
    }

    @Test
    fun `prints the java executable and the argument file of the provider's module`() {
        assertEquals(0, cli().run(listOf("mcp", "hot-reload")), err.toString())

        assertEquals("$java\n$worktree/build/taxilane/hot-mcp/desktopApp/server.argfile\n", out.toString())
        assertEquals(listOf(":desktopApp"), reader.modules)
    }

    @Test
    fun `a module given on the command line wins over the provider's`() {
        cli(declared = false).run(listOf("mcp", "hot-reload", ":apps:desktop"))

        assertEquals(listOf(":apps:desktop"), reader.modules)
        assertTrue(out.endsWith("/hot-mcp/apps-desktop/server.argfile\n"))
    }

    @Test
    fun `without a module or provider nothing reaches standard output and the exit is non-zero`() {
        assertEquals(1, cli(declared = false).run(listOf("mcp", "hot-reload")))

        assertEquals("", out.toString())
        assertTrue(err.contains("taxilane mcp hot-reload :desktopApp"), err.toString())
    }

    @Test
    fun `a launch that can't be read fails with nothing on standard output`() {
        assertEquals(1, cli(launchReader = HotMcpLaunchReader.NONE).run(listOf("mcp", "hot-reload")))

        assertEquals("", out.toString())
        assertTrue(err.contains("Gradle couldn't read the Hot Reload MCP server of :desktopApp"), err.toString())
    }

    @Test
    fun `outside a repository it fails with nothing on standard output`() {
        assertEquals(1, cli(workingDirectory = "/tmp").run(listOf("mcp", "hot-reload")))

        assertEquals("", out.toString())
    }

    @Test
    fun `parses the server and an optional module`() {
        assertEquals(McpHotReloadCommand(), command("mcp", "hot-reload"))
        assertEquals(McpHotReloadCommand(":desktopApp"), command("mcp", "hot-reload", ":desktopApp"))
    }

    @Test
    fun `rejects a missing or unknown server, options and extra modules`() {
        assertEquals("'mcp' needs a server: hot-reload", usageError("mcp"))
        assertEquals("unknown MCP server 'playwright' for 'mcp'; the only one is hot-reload", usageError("mcp", "playwright"))
        assertEquals("unknown option '--json' for 'mcp hot-reload'", usageError("mcp", "hot-reload", "--json"))
        assertEquals("'mcp hot-reload' takes a single module, got ':a :b'", usageError("mcp", "hot-reload", ":a", ":b"))
    }

    @Test
    fun `the help lists the command`() {
        assertTrue(CliHelp.USAGE.contains("mcp hot-reload [<module>]"))
        assertTrue(CliHelp.forCommand("mcp").contains("java @<file>"))
    }

    private fun command(vararg args: String): CliCommand = assertIs<ParsedArguments.Command>(parseArguments(args.toList())).command

    private fun usageError(vararg args: String): String = assertIs<ParsedArguments.UsageError>(parseArguments(args.toList())).message
}

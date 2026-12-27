package dev.taxilane.cli

import dev.taxilane.domain.model.UserFile
import dev.taxilane.engine.fakeEngine
import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeHerdrConfigSource
import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.FakeLauncherFiles
import dev.taxilane.domain.FakeMachineCapacity
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeResourceLimitsRepository
import dev.taxilane.domain.FakeUserPath
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.io.AppInstanceLock
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.CapacityProfile
import dev.taxilane.domain.model.HerdrPlugin
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.usecase.AgentInstructionsBlock
import dev.taxilane.domain.usecase.ClaudeCodeHooks
import dev.taxilane.domain.usecase.CommandLineTool
import dev.taxilane.infrastructure.TaxilaneFiles
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail

class UninstallCommandTest {

    private val home = "/home/dev"
    private val repository = "/home/dev/projects/main-repo"
    private val settings = "/home/dev/.claude/settings.json"
    private val codex = "/home/dev/.codex/AGENTS.md"
    private val gemini = "/home/dev/.gemini/GEMINI.md"
    private val taxilaneFiles = TaxilaneFiles(home)
    private val folder = taxilaneFiles.folder.toString()
    private val lockFile = taxilaneFiles.appLock.toString()
    private val out = StringBuilder()
    private val err = StringBuilder()
    private val files = FakeFileManager()
    private val wiring = FakeKmpTestWiring()
    private val launcherFiles = FakeLauncherFiles()

    private val executor = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult =
            CommandResult(command, 128, "", "not a git repository")
    }

    private class Lock(private val held: Boolean, private val probed: () -> Unit = {}) : AppInstanceLock {
        override fun isHeldByAnyInstance(): Boolean = held.also { probed() }
        override fun acquire() = !held
        override fun release() = Unit
    }

    private fun cli(
        answer: String? = null,
        lock: AppInstanceLock = Lock(held = false),
        herdr: HerdrClient = object : HerdrClient by FakeHerdrClient() {
            override fun isInstalled() = false
        },
        workingDirectory: String = home,
        channel: InstallChannel = InstallChannel.DMG,
    ): TaxilaneCli {
        val environment = hostEnvironment(home)
        return TaxilaneCli(
            engine = fakeEngine(
                cliEnginePorts(
                    executor = executor,
                    fileManager = files,
                    projectRepository = FakeProjectRepository(emptyList()),
                    provisioningSource = FakeRepositoryProvisioningSource(),
                    gradleDaemons = FakeGradleDaemonSource(),
                    gradleUserHome = "$home/.gradle",
                    environmentStateStore = FakeEnvironmentStateStore(),
                    portProbe = FakePortProbe(),
                    androidSdk = FakeAndroidSdk(),
                    appleSimulators = FakeAppleSimulators(),
                    kmpTestWiring = wiring,
                    resourceLimits = FakeResourceLimitsRepository(ResourceSettings(CapacityProfile.PER_WORKTREE)),
                    machineCapacity = FakeMachineCapacity(),
                    derivedData = FakeDerivedDataSource(),
                    herdrConfig = FakeHerdrConfigSource(),
                    environment = environment,
                    herdr = herdr,
                    workingDirectory = workingDirectory,
                ),
            ),
            workingDirectory = workingDirectory,
            out = out,
            err = err,
            canonicalPath = { it.trimEnd('/') },
            environment = environment,
            readAnswer = { answer },
            appLock = lock,
            commandLineTool = CommandLineTool(
                os = HostOs.MACOS,
                appLauncher = null,
                home = home,
                pathFolders = { listOf("/usr/bin", "$home/.local/bin") },
                userBinFolders = listOf("$home/.local/bin"),
                findTaxilane = { null },
                files = launcherFiles,
                userPath = FakeUserPath(),
            ),
            installChannel = { channel },
        )
    }

    private fun installEverything() {
        files.writeText(settings, "{\n  \"model\": \"opus\"\n}\n")
        ClaudeCodeHooks(files).install(UserFile(settings)).getOrThrow()
        AgentInstructionsBlock(files).install(UserFile(codex)).getOrThrow()
        AgentInstructionsBlock(files).install(UserFile(gemini)).getOrThrow()
        wiring.installed = true
        launcherFiles.links["$home/.local/bin/taxilane"] = "/Applications/Taxilane.app/Contents/MacOS/Taxilane"
        launcherFiles.others += "/Applications/Taxilane.app/Contents/MacOS/Taxilane"
        files.writeText(folder, "")
    }

    private fun parsed(vararg args: String): CliCommand = (parseArguments(args.toList()) as ParsedArguments.Command).command

    @Test
    fun `uninstall parses --yes, -y and --json`() {
        assertEquals(UninstallCommand(), parsed("uninstall"))
        assertEquals(UninstallCommand(yes = true), parsed("uninstall", "--yes"))
        assertEquals(UninstallCommand(yes = true, json = true), parsed("uninstall", "-y", "--json"))
    }

    @Test
    fun `uninstall rejects other arguments`() {
        assertEquals(ParsedArguments.UsageError("unknown option '--all' for 'uninstall'"), parseArguments(listOf("uninstall", "--all")))
        assertEquals(ParsedArguments.UsageError("'uninstall' takes no arguments, got 'now'"), parseArguments(listOf("uninstall", "now")))
    }

    @Test
    fun `uninstall has its own help`() {
        assertIs<CliCommand.CommandHelp>(parsed("uninstall", "--help"))
        assertEquals(0, cli().run(listOf("uninstall", "--help")))
        assertTrue(out.contains("uninstall [--yes] [--json]"), out.toString())
        assertTrue(CliHelp.USAGE.contains("uninstall [--yes] [--json]"))
    }

    @Test
    fun `answering no lists the items and removes nothing`() {
        installEverything()

        assertEquals(0, cli(answer = "n").run(listOf("uninstall")))

        assertTrue(out.contains("  - Claude Code hooks  $settings"), out.toString())
        assertTrue(out.contains("  - Taxilane folder  $folder"), out.toString())
        assertTrue(out.contains("Nothing removed."), out.toString())
        assertTrue(err.contains("Remove them? [y/N] "), err.toString())
        assertTrue(wiring.installed)
        assertTrue(files.exists(folder))
    }

    @Test
    fun `answering yes removes everything`() {
        installEverything()

        assertEquals(0, cli(answer = "y").run(listOf("uninstall")), err.toString())

        assertFalse(wiring.installed)
        assertFalse(files.exists(folder))
    }

    @Test
    fun `--yes removes everything without asking and keeps the rest of each file`() {
        installEverything()

        assertEquals(0, cli().run(listOf("uninstall", "--yes")), err.toString())

        assertFalse(err.contains("[y/N]"), err.toString())
        assertTrue(out.contains("Removed Claude Code hooks"), out.toString())
        assertTrue(out.contains("Removed Taxilane folder"), out.toString())
        assertEquals("{\n  \"model\": \"opus\"\n}\n", files.writtenTexts.getValue(settings))
        assertEquals("", files.writtenTexts.getValue(codex))
        assertFalse(wiring.installed)
        assertTrue(launcherFiles.links.isEmpty())
        assertFalse(files.exists(folder))
    }

    @Test
    fun `a second run has nothing to remove and creates nothing`() {
        installEverything()
        cli().run(listOf("uninstall", "--yes"))
        out.clear()

        assertEquals(0, cli().run(listOf("uninstall", "--yes")))

        assertEquals("Nothing to remove: Taxilane left nothing on this machine.\n", out.toString())
        assertFalse(files.exists(folder))
    }

    @Test
    fun `--json without --yes only reports what it would remove`() {
        files.writeText(folder, "")

        assertEquals(0, cli().run(listOf("uninstall", "--json")))

        val json = Json.parseToJsonElement(out.toString()).jsonObject
        assertEquals("false", json.getValue("applied").jsonPrimitive.content)
        val item = json.getValue("items").jsonArray.single().jsonObject
        assertEquals("taxilane-folder", item.getValue("kind").jsonPrimitive.content)
        assertEquals(folder, item.getValue("path").jsonPrimitive.content)
        assertEquals("pending", item.getValue("outcome").jsonPrimitive.content)
        assertEquals(0, json.getValue("notes").jsonArray.size)
        assertTrue(files.exists(folder))
        assertEquals("", err.toString())
    }

    @Test
    fun `--json --yes removes and reports each outcome`() {
        files.writeText(settings, "{ \"hooks\": \"taxilane hook agent-state\"")
        files.writeText(folder, "")

        assertEquals(1, cli().run(listOf("uninstall", "--json", "--yes")))

        val json = Json.parseToJsonElement(out.toString()).jsonObject
        assertEquals("true", json.getValue("applied").jsonPrimitive.content)
        val items = json.getValue("items").jsonArray.map { it.jsonObject }
        assertEquals(listOf("failed", "removed"), items.map { it.getValue("outcome").jsonPrimitive.content })
        assertTrue(items[0].getValue("error").jsonPrimitive.content.contains(settings))
        assertFalse("error" in items[1])
    }

    @Test
    fun `--json --yes exits 0 when everything is removed`() {
        files.writeText(folder, "")

        assertEquals(0, cli().run(listOf("uninstall", "--json", "--yes")))
    }

    @Test
    fun `a failure is reported and the rest are still removed`() {
        files.writeText(settings, "{ \"hooks\": \"taxilane hook agent-state\"")
        wiring.installed = true
        files.writeText(folder, "")

        assertEquals(1, cli().run(listOf("uninstall", "--yes")))

        assertTrue(err.contains("taxilane: couldn't remove Claude Code hooks ($settings): "), err.toString())
        assertTrue(out.contains("Removed Gradle init script"), out.toString())
        assertFalse(wiring.installed)
        assertFalse(files.exists(folder))
        assertEquals("{ \"hooks\": \"taxilane hook agent-state\"", files.writtenTexts.getValue(settings))
    }

    @Test
    fun `it refuses while the app is open`() {
        installEverything()
        files.writeText(lockFile, "")

        assertEquals(1, cli(lock = Lock(held = true)).run(listOf("uninstall", "--yes")))

        assertTrue(err.contains("quit it first, or use \"Uninstall Taxilane…\" in its preferences"), err.toString())
        assertTrue(wiring.installed)
        assertTrue(files.exists(folder))
    }

    @Test
    fun `without the lock file the app isn't probed`() {
        val lock = Lock(held = true) { fail("probing the lock creates ~/.taxilane") }

        assertEquals(0, cli(lock = lock).run(listOf("uninstall", "--yes")))
    }

    @Test
    fun `a lock file nobody holds doesn't stop it`() {
        files.writeText(lockFile, "")
        files.writeText(folder, "")

        assertEquals(0, cli().run(listOf("uninstall", "--yes")), err.toString())
        assertFalse(files.exists(folder))
    }

    @Test
    fun `the Herdr plugin is mentioned and not removed`() {
        val plugin = HerdrPlugin(HerdrPlugin.TAXILANE_PLUGIN_ID, enabled = true, sourceKind = "local", root = "/home/dev/plugins/herdr")
        val herdr = FakeHerdrClient(plugins = listOf(plugin))
        files.writeText(folder, "")

        assertEquals(0, cli(herdr = herdr).run(listOf("uninstall", "--yes")))

        assertTrue(out.contains("Taxilane's Herdr plugin stays; remove it with: herdr plugin unlink ${HerdrPlugin.TAXILANE_PLUGIN_ID}"), out.toString())
        assertEquals(emptyList(), herdr.pluginSteps)
    }

    @Test
    fun `the Herdr note shows even when nothing else is left`() {
        val plugin = HerdrPlugin(HerdrPlugin.TAXILANE_PLUGIN_ID, enabled = true, sourceKind = "github", root = "/home/dev/plugins/herdr")

        assertEquals(0, cli(herdr = FakeHerdrClient(plugins = listOf(plugin))).run(listOf("uninstall")))

        assertTrue(out.contains("Nothing to remove"), out.toString())
        assertTrue(out.contains("herdr plugin uninstall ${HerdrPlugin.TAXILANE_PLUGIN_ID}"), out.toString())
    }

    @Test
    fun `project files are kept`() {
        val projectSettings = ClaudeCodeHooks.projectSettingsPath(repository)
        val projectInstructions = "$repository/AGENTS.md"
        ClaudeCodeHooks(files).install(UserFile(projectSettings)).getOrThrow()
        AgentInstructionsBlock(files).install(UserFile(projectInstructions)).getOrThrow()
        val before = files.writtenTexts.toMap()
        files.writeText(folder, "")

        assertEquals(0, cli(workingDirectory = repository).run(listOf("uninstall", "--yes")))

        assertEquals(before.getValue(projectSettings), files.writtenTexts.getValue(projectSettings))
        assertEquals(before.getValue(projectInstructions), files.writtenTexts.getValue(projectInstructions))
    }

    @Test
    fun `Homebrew's link is kept and not listed`() {
        launcherFiles.links["$home/.local/bin/taxilane"] = "/Applications/Taxilane.app/Contents/MacOS/Taxilane"
        launcherFiles.others += "/Applications/Taxilane.app/Contents/MacOS/Taxilane"
        files.writeText(folder, "")

        assertEquals(0, cli(channel = InstallChannel.HOMEBREW).run(listOf("uninstall", "--yes")))

        assertFalse(out.contains("launcher"), out.toString())
        assertEquals(1, launcherFiles.links.size)
    }

    @Test
    fun `the Herdr note shows when the answer is no`() {
        val plugin = HerdrPlugin(HerdrPlugin.TAXILANE_PLUGIN_ID, enabled = true, sourceKind = "github", root = "/home/dev/plugins/herdr")
        files.writeText(folder, "")

        assertEquals(0, cli(answer = "n", herdr = FakeHerdrClient(plugins = listOf(plugin))).run(listOf("uninstall")))

        assertTrue(out.contains("herdr plugin uninstall ${HerdrPlugin.TAXILANE_PLUGIN_ID}"), out.toString())
        assertTrue(out.contains("Nothing removed."), out.toString())
    }
}

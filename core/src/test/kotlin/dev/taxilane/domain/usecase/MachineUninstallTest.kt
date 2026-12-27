package dev.taxilane.domain.usecase

import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.FakeLauncherFiles
import dev.taxilane.domain.FakeUserPath
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.KmpTestWiring
import dev.taxilane.domain.model.HerdrPlugin
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.UserFile
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MachineUninstallTest {

    private val settings = "/home/dev/.claude/settings.json"
    private val codex = "/home/dev/.codex/AGENTS.md"
    private val gemini = "/home/dev/.gemini/GEMINI.md"
    private val folder = "/home/dev/.taxilane"
    private val appLauncher = "/Applications/Taxilane.app/Contents/MacOS/Taxilane"
    private val link = "/home/dev/.local/bin/taxilane"

    private val files = FakeFileManager()
    private val wiring = FakeKmpTestWiring()
    private val launcherFiles = FakeLauncherFiles()
    private val userPath = FakeUserPath()
    private val paths = MachineUninstallPaths(settings, codex, gemini, folder)

    private fun unixTool(found: String? = null) = CommandLineTool(
        os = HostOs.MACOS,
        appLauncher = null,
        home = "/home/dev",
        pathFolders = { listOf("/usr/bin", "/home/dev/.local/bin") },
        userBinFolders = listOf("/home/dev/.local/bin"),
        findTaxilane = { found },
        files = launcherFiles,
        userPath = userPath,
    )

    private fun uninstall(
        tool: CommandLineTool = unixTool(),
        herdr: HerdrPluginHealth? = null,
        kmp: KmpTestWiring = wiring,
        uninstallPaths: MachineUninstallPaths = paths,
        channel: InstallChannel = InstallChannel.DMG,
    ) = MachineUninstall(files, kmp, tool, uninstallPaths, herdr) { channel }

    private fun installEverything() {
        files.writeText(settings, "{\n  \"model\": \"opus\"\n}\n")
        ClaudeCodeHooks(files).install(UserFile(settings)).getOrThrow()
        files.writeText(codex, "# My rules\n")
        AgentInstructionsBlock(files).install(UserFile(codex)).getOrThrow()
        AgentInstructionsBlock(files).install(UserFile(gemini)).getOrThrow()
        wiring.installed = true
        launcherFiles.links[link] = appLauncher
        launcherFiles.others += appLauncher
        files.writeText("$folder/settings.json", "{}")
        files.writeText(folder, "")
    }

    @Test
    fun `everything installed is listed in removal order, the folder last`() = runTest {
        installEverything()

        val preview = uninstall().preview()

        assertEquals(
            listOf(
                UninstallItem(UninstallItemKind.CLAUDE_HOOKS, settings),
                UninstallItem(UninstallItemKind.CODEX_GUIDE, codex),
                UninstallItem(UninstallItemKind.GEMINI_GUIDE, gemini),
                UninstallItem(UninstallItemKind.GRADLE_INIT_SCRIPT, wiring.initScriptPath()),
                UninstallItem(UninstallItemKind.COMMAND_LINE_TOOL, link),
                UninstallItem(UninstallItemKind.TAXILANE_FOLDER, folder),
            ),
            preview.items,
        )
        assertFalse(preview.isEmpty)
        assertNull(preview.herdrRemoval)
    }

    @Test
    fun `applying removes every item and keeps the rest of each edited file`() = runTest {
        installEverything()
        val machine = uninstall()

        val outcomes = machine.apply(machine.preview().items)

        assertTrue(outcomes.all { it.removed })
        assertEquals("{\n  \"model\": \"opus\"\n}\n", files.writtenTexts.getValue(settings))
        assertEquals("# My rules\n", files.writtenTexts.getValue(codex))
        assertFalse(wiring.installed)
        assertNull(launcherFiles.links[link])
        assertEquals(listOf(folder), files.deletedRecursively)
        assertTrue(machine.preview().isEmpty)
    }

    @Test
    fun `a clean machine has nothing to remove`() = runTest {
        val preview = uninstall().preview()

        assertTrue(preview.isEmpty)
        assertEquals(emptyList(), preview.items)
    }

    @Test
    fun `only what is present is listed`() = runTest {
        ClaudeCodeHooks(files).install(UserFile(settings)).getOrThrow()
        files.writeText(folder, "")

        val kinds = uninstall().preview().items.map { it.kind }

        assertEquals(listOf(UninstallItemKind.CLAUDE_HOOKS, UninstallItemKind.TAXILANE_FOLDER), kinds)
    }

    @Test
    fun `a launcher the app didn't create is neither listed nor removed`() = runTest {
        val homebrew = "/opt/homebrew/bin/taxilane"
        launcherFiles.links[homebrew] = "/opt/homebrew/Caskroom/taxilane/1.0/Taxilane.app/Contents/MacOS/taxilane-cli"
        launcherFiles.others += homebrew

        val machine = uninstall(unixTool(found = homebrew))

        assertTrue(machine.preview().isEmpty)
        assertEquals(1, launcherFiles.links.size)
    }

    @Test
    fun `settings Claude Code can't read fail while the rest are removed`() = runTest {
        files.writeText(settings, "{ \"hooks\": [ \"taxilane hook agent-state\"")
        wiring.installed = true
        files.writeText(folder, "")
        val machine = uninstall()

        val outcomes = machine.apply(machine.preview().items)

        assertEquals(listOf(UninstallItemKind.CLAUDE_HOOKS, UninstallItemKind.GRADLE_INIT_SCRIPT, UninstallItemKind.TAXILANE_FOLDER), outcomes.map { it.item.kind })
        assertFalse(outcomes[0].removed)
        assertTrue(outcomes[0].error!!.contains(settings))
        assertTrue(outcomes.drop(1).all { it.removed })
        assertEquals("{ \"hooks\": [ \"taxilane hook agent-state\"", files.writtenTexts.getValue(settings))
        assertFalse(wiring.installed)
    }

    @Test
    fun `unreadable settings that mention legacy hooks are listed too`() = runTest {
        files.writeText(settings, "{ \"command\": \"shogun hook agent-state\"")

        assertEquals(listOf(UninstallItemKind.CLAUDE_HOOKS), uninstall().preview().items.map { it.kind })
    }

    @Test
    fun `unreadable settings without Taxilane hooks aren't listed`() = runTest {
        files.writeText(settings, "{ not json")

        assertTrue(uninstall().preview().isEmpty)
    }

    @Test
    fun `a failure without a message names the error`() = runTest {
        val failing = object : KmpTestWiring by wiring {
            override fun uninstallInitScript() = throw IllegalStateException()
        }
        wiring.installed = true
        val machine = uninstall(kmp = failing)

        val outcome = machine.apply(machine.preview().items).single()

        assertEquals("IllegalStateException", outcome.error)
    }

    @Test
    fun `on Windows the launcher and its PATH entry are removed before the folder that holds it`() = runTest {
        val home = "C:\\Users\\dev"
        val shim = "$home\\.taxilane\\bin\\taxilane.cmd"
        val java = "C:\\Users\\dev\\AppData\\Local\\Taxilane\\runtime\\bin\\java.exe"
        launcherFiles.texts[shim] = "@\"$java\" -cp \"C:\\Users\\dev\\AppData\\Local\\Taxilane\\app\\*\" dev.taxilane.MainKt %*\r\n"
        launcherFiles.others += java
        userPath.entries += "$home\\.taxilane\\bin"
        val windowsFolder = "$home\\.taxilane"
        files.writeText(windowsFolder, "")
        val tool = CommandLineTool(
            os = HostOs.WINDOWS,
            appLauncher = null,
            home = home,
            pathFolders = { listOf("C:\\Windows", "$home\\.taxilane\\bin") },
            userBinFolders = emptyList(),
            findTaxilane = { null },
            files = launcherFiles,
            userPath = userPath,
        )
        val machine = uninstall(tool, uninstallPaths = paths.copy(taxilaneFolder = windowsFolder))

        val items = machine.preview().items
        val outcomes = machine.apply(items)

        assertEquals(listOf(UninstallItemKind.COMMAND_LINE_TOOL, UninstallItemKind.TAXILANE_FOLDER), items.map { it.kind })
        assertTrue(outcomes.all { it.removed })
        assertNull(launcherFiles.texts[shim])
        assertEquals(emptyList(), userPath.entries)
        assertEquals(listOf(windowsFolder), files.deletedRecursively)
    }

    @Test
    fun `a folder that can't be deleted is reported`() = runTest {
        files.writeText(folder, "")
        files.lockedFolders = setOf(folder)
        val machine = uninstall()

        val outcome = machine.apply(machine.preview().items).single()

        assertFalse(outcome.removed)
    }

    @Test
    fun `the Herdr plugin is noted with the command that removes it`() = runTest {
        val plugin = HerdrPlugin(HerdrPlugin.TAXILANE_PLUGIN_ID, enabled = true, sourceKind = "github", root = "/home/dev/plugins/checkout")
        val herdr = FakeHerdrClient(plugins = listOf(plugin))

        val preview = uninstall(herdr = HerdrPluginHealth(herdr)).preview()

        assertEquals(listOf("herdr", "plugin", "uninstall", HerdrPlugin.TAXILANE_PLUGIN_ID), preview.herdrRemoval)
        assertEquals(emptyList(), herdr.pluginSteps)
    }

    @Test
    fun `without the Herdr plugin there is no note`() = runTest {
        assertNull(uninstall(herdr = HerdrPluginHealth(FakeHerdrClient())).preview().herdrRemoval)
    }

    @Test
    fun `a launcher linked like the app's is kept when Homebrew installed Taxilane`() = runTest {
        launcherFiles.links[link] = appLauncher
        launcherFiles.others += appLauncher

        val preview = uninstall(channel = InstallChannel.HOMEBREW).preview()

        assertTrue(preview.isEmpty)
        assertEquals(appLauncher, launcherFiles.links[link])
    }

    @Test
    fun `without a known channel the app's launcher is listed`() = runTest {
        launcherFiles.links[link] = appLauncher
        launcherFiles.others += appLauncher

        val kinds = MachineUninstall(files, wiring, unixTool(), paths).preview().items.map { it.kind }

        assertEquals(listOf(UninstallItemKind.COMMAND_LINE_TOOL), kinds)
    }

    @Test
    fun `settings that can't be read at all aren't listed and don't stop the preview`() = runTest {
        val unreadable = object : FileManager by files {
            override fun readText(path: String): String? = if (path == settings) throw java.io.IOException("denied") else files.readText(path)
        }
        files.writeText(folder, "")

        val kinds = MachineUninstall(unreadable, wiring, unixTool(), paths).preview().items.map { it.kind }

        assertEquals(listOf(UninstallItemKind.TAXILANE_FOLDER), kinds)
    }

    @Test
    fun `ShogunAi's init script is listed and removed without being migrated first`() = runTest {
        wiring.legacyInstalled = true
        val machine = uninstall()

        val items = machine.preview().items

        assertEquals(listOf(UninstallItemKind.GRADLE_INIT_SCRIPT), items.map { it.kind })
        assertEquals(0, wiring.installs)
        assertTrue(machine.apply(items).single().removed)
        assertFalse(wiring.hasInitScript())
    }

    @Test
    fun `linked files lose what Taxilane added and keep their links`() = runTest {
        val linked = InMemoryFileManager()
        val targets = mapOf(settings to "/dotfiles/settings.json", codex to "/dotfiles/AGENTS.md")
        linked.writeText("/dotfiles/settings.json", "{}")
        linked.writeText("/dotfiles/AGENTS.md", "# Mine\n")
        targets.forEach { (link, target) -> linked.createSymbolicLink(target, link) }
        ClaudeCodeHooks(linked).install(UserFile(settings)).getOrThrow()
        AgentInstructionsBlock(linked).install(UserFile(codex)).getOrThrow()
        val uninstall = MachineUninstall(linked, FakeKmpTestWiring(), unixTool(), paths)

        val outcomes = uninstall.apply(uninstall.preview().items)

        assertEquals(listOf(UninstallItemKind.CLAUDE_HOOKS, UninstallItemKind.CODEX_GUIDE), outcomes.map { it.item.kind })
        assertTrue(outcomes.all { it.removed })
        assertTrue(targets.keys.all(linked::isSymbolicLink))
        assertEquals("# Mine\n", linked.readText("/dotfiles/AGENTS.md"))
        assertFalse("taxilane" in linked.readText("/dotfiles/settings.json").orEmpty())
    }

    @Test
    fun `a linked file that can't be written is listed and reported as failed`() = runTest {
        val linked = InMemoryFileManager()
        linked.writeText("/dotfiles/settings.json", "{}")
        ClaudeCodeHooks(linked).install(UserFile("/dotfiles/settings.json")).getOrThrow()
        linked.createSymbolicLink("/dotfiles/settings.json", settings)
        linked.readOnly += "/dotfiles/settings.json"
        val uninstall = MachineUninstall(linked, FakeKmpTestWiring(), unixTool(), paths)

        val item = uninstall.preview().items.single()
        assertTrue("/dotfiles/settings.json can't be written" in item.problem?.message.orEmpty())
        val outcome = uninstall.apply(listOf(item)).single()

        assertFalse(outcome.removed)
        assertTrue("/dotfiles/settings.json can't be written" in outcome.error.orEmpty())
    }
}

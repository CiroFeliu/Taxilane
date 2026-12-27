package dev.taxilane.ui.shell

import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.io.UserPathEntries
import dev.taxilane.domain.model.HooksInstallState
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.UserFile
import dev.taxilane.domain.usecase.ClaudeCodeHooks
import dev.taxilane.domain.usecase.CommandLineTool
import dev.taxilane.domain.usecase.CommandLineToolError
import dev.taxilane.domain.model.CommandLineToolState
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClaudeHooksStateTest {

    private val path = "/home/dev/.claude/settings.json"
    private val appLauncher = "/Applications/Taxilane.app/Contents/MacOS/Taxilane"
    private val files = InMemoryFileManager()
    private val launcherFiles = FakeLauncherFiles()

    private fun tool(found: String? = "/usr/local/bin/taxilane", appLauncher: String? = this.appLauncher) = CommandLineTool(
        os = HostOs.MACOS,
        appLauncher = appLauncher,
        home = "/home/dev",
        pathFolders = { listOf("/usr/bin", "/usr/local/bin") },
        userBinFolders = listOf("/usr/local/bin"),
        findTaxilane = { found },
        files = launcherFiles,
        userPath = object : UserPathEntries {
            override suspend fun contains(folder: String) = false
            override suspend fun add(folder: String) = Unit
            override suspend fun remove(folder: String) = Unit
        },
    )

    private fun state(tool: CommandLineTool = tool()) = ClaudeHooksState(
        hooks = ClaudeCodeHooks(files),
        settingsPath = { path },
        tool = tool,
        installNotice = NoticeDismissal({ false }) {},
        repairNotice = NoticeDismissal({ false }) {},
    )

    private fun installedByApp() {
        launcherFiles.links["/usr/local/bin/taxilane"] = appLauncher
        launcherFiles.others += appLauncher
    }

    @Test
    fun `before reading anything the tool is neither ready nor in need of attention and nothing is suggested`() {
        val state = state()

        assertFalse(state.toolReady)
        assertFalse(state.canChangeHooks)
        assertFalse(state.toolNeedsAttention)
        assertFalse(state.suggestsInstalling)
        assertFalse(state.canRemove)
        assertNull(state.installAction)
    }

    @Test
    fun `settings that can't be read leave no status and show the error, which can be dismissed`() = runBlocking<Unit> {
        files.writeText(path, "{ not json")
        val state = state()

        state.refresh()

        assertNull(state.status)
        assertNotNull(state.error)
        state.dismissError()
        assertNull(state.error)
    }

    @Test
    fun `installing the tool in a build that isn't an installed app fails and can be dismissed`() = runBlocking<Unit> {
        val state = state(tool(found = null, appLauncher = null))

        state.installTool()

        assertNull(state.toolInstallation)
        assertIs<CommandLineToolError.NotPackaged>(state.toolError)
        assertEquals(CommandLineToolState.MISSING, state.toolStatus?.state)
        state.dismissToolError()
        assertNull(state.toolError)
    }

    @Test
    fun `removing the tool the app installed deletes its link`() = runBlocking<Unit> {
        installedByApp()
        val state = state(tool(found = null))
        state.refresh()
        assertTrue(state.toolStatus!!.installedByApp)

        state.removeTool()

        assertNull(state.toolInstallation)
        assertNull(state.toolError)
        assertEquals(CommandLineToolState.MISSING, state.toolStatus?.state)
        assertTrue(launcherFiles.links.isEmpty())
    }

    @Test
    fun `removing the hooks is offered even when the tool isn't ready`() = runBlocking<Unit> {
        val state = state(tool(found = null))
        state.refresh()
        assertFalse(state.canChangeHooks)

        state.request(HooksAction.INSTALL)
        assertNull(state.pending)
        state.request(HooksAction.REMOVE)

        assertEquals(HooksAction.REMOVE, state.pending?.action)
    }

    @Test
    fun `a preview of settings that can't be read shows the error instead`() = runBlocking<Unit> {
        val state = state()
        state.refresh()
        files.writeText(path, "{ not json")

        state.request(HooksAction.INSTALL)

        assertNull(state.pending)
        assertNotNull(state.error)
    }

    @Test
    fun `confirming with nothing pending does nothing`() = runBlocking<Unit> {
        val state = state()
        state.refresh()

        state.confirm()

        assertEquals(HooksInstallState.MISSING, state.status?.state)
        assertNull(files.readText(path))
    }

    @Test
    fun `a change that fails to apply shows the error and keeps the last status read`() = runBlocking<Unit> {
        val state = state()
        state.refresh()
        state.request(HooksAction.INSTALL)
        files.writeText(path, "{ not json")

        state.confirm()

        assertNotNull(state.error)
        assertEquals(HooksInstallState.MISSING, state.status?.state)
        assertNull(state.pending)
    }

    @Test
    fun `installed hooks whose command is broken suggest repairing it until it works`() = runBlocking<Unit> {
        ClaudeCodeHooks(files).install(UserFile(path))
        launcherFiles.links["/usr/local/bin/taxilane"] = appLauncher
        val state = state()

        state.refresh()

        assertEquals(CommandLineToolState.BROKEN, state.toolStatus?.state)
        assertTrue(state.suggestsRepairing)
        assertFalse(state.suggestsInstalling)
        assertNull(state.installAction)

        launcherFiles.others += appLauncher
        state.installTool()

        assertFalse(state.suggestsRepairing)
    }

    @Test
    fun `a broken command without hooks doesn't suggest a repair`() = runBlocking<Unit> {
        launcherFiles.links["/usr/local/bin/taxilane"] = appLauncher
        val state = state()

        state.refresh()

        assertTrue(state.toolNeedsRepair)
        assertFalse(state.suggestsRepairing)
        assertTrue(state.suggestsInstalling)
    }

    private suspend fun ClaudeHooksState.awaitHooksStatus(expected: HooksInstallState) = withTimeout(5_000) {
        while (status?.state != expected) yield()
    }

    @Test
    fun `the hooks' status is shown while the tool's status is still being read`() = runBlocking<Unit> {
        val userPath = SlowUserPath()
        val state = state(userPath.tool())
        val refresh = launch { state.refresh() }

        state.awaitHooksStatus(HooksInstallState.MISSING)

        assertNull(state.toolStatus)
        assertFalse(state.toolNeedsAttention)
        assertFalse(state.suggestsInstalling)
        assertFalse(refresh.isCompleted)
        state.request(HooksAction.INSTALL)
        assertNull(state.pending)

        userPath.answer(contained = true)
        refresh.join()

        assertTrue(state.canChangeHooks)
        assertTrue(state.suggestsInstalling)
        state.request(HooksAction.INSTALL)
        assertEquals(HooksAction.INSTALL, state.pending?.action)
    }

    @Test
    fun `installed hooks can be removed while the tool's status is still being read`() = runBlocking<Unit> {
        ClaudeCodeHooks(files).install(UserFile(path))
        val userPath = SlowUserPath()
        val state = state(userPath.tool())
        val refresh = launch { state.refresh() }

        state.awaitHooksStatus(HooksInstallState.INSTALLED)

        assertNull(state.toolStatus)
        assertTrue(state.canRemove)
        state.request(HooksAction.REMOVE)
        assertEquals(HooksAction.REMOVE, state.pending?.action)
        userPath.answer(contained = true)
        refresh.join()
    }

    @Test
    fun `reading again keeps the tool's last status until the new one arrives`() = runBlocking<Unit> {
        val userPath = SlowUserPath()
        var onPath = true
        val state = state(userPath.tool(pathFolders = { if (onPath) listOf("C:\\tools") else emptyList() }))
        state.refresh()
        assertEquals(CommandLineToolState.AVAILABLE, state.toolStatus?.state)
        onPath = false
        ClaudeCodeHooks(files).install(UserFile(path))
        val refresh = launch { state.refresh() }

        state.awaitHooksStatus(HooksInstallState.INSTALLED)

        assertEquals(CommandLineToolState.AVAILABLE, state.toolStatus?.state)
        userPath.answer(contained = false)
        refresh.join()
        assertEquals(CommandLineToolState.INSTALLED_NOT_ON_PATH, state.toolStatus?.state)
    }

    @Test
    fun `a tool status that can't be read leaves the hooks shown and can be read again`() = runBlocking<Unit> {
        val userPath = SlowUserPath().apply { fail(IllegalStateException("PowerShell timed out")) }
        var onPath = false
        val state = state(userPath.tool(pathFolders = { if (onPath) listOf("C:\\tools") else emptyList() }))

        state.refresh()

        assertEquals(HooksInstallState.MISSING, state.status?.state)
        assertNull(state.toolStatus)
        assertEquals("PowerShell timed out", state.toolReadError?.message)
        assertFalse(state.canChangeHooks)

        onPath = true
        state.refreshTool()

        assertNull(state.toolReadError)
        assertTrue(state.canChangeHooks)
    }

    @Test
    fun `a failed read keeps the tool's last status`() = runBlocking<Unit> {
        val userPath = SlowUserPath().apply { fail(IllegalStateException("PowerShell timed out")) }
        var onPath = true
        val state = state(userPath.tool(pathFolders = { if (onPath) listOf("C:\\tools") else emptyList() }))
        state.refresh()
        onPath = false

        state.refresh()

        assertNotNull(state.toolReadError)
        assertEquals(CommandLineToolState.AVAILABLE, state.toolStatus?.state)
    }

    @Test
    fun `before the command is read nothing is offered about it`() {
        val state = state()

        assertFalse(state.offersToolInstallation)
        assertFalse(state.toolNeedsRepair)
    }
}

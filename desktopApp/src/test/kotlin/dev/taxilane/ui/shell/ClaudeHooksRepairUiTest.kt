package dev.taxilane.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.io.UserPathEntries
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.UserFile
import dev.taxilane.domain.usecase.ClaudeCodeHooks
import dev.taxilane.domain.usecase.CommandLineTool
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.LocalStrings
import kotlinx.coroutines.runBlocking
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ClaudeHooksRepairUiTest {

    private val path = "C:\\Users\\dev\\.claude\\settings.json"
    private val folder = "C:\\Users\\dev\\.taxilane\\bin"
    private val files = InMemoryFileManager()
    private val launcherFiles = FakeLauncherFiles()
    private var installDismissed = false
    private var repairDismissed = false
    private var settingsLocked = false

    private val tool = CommandLineTool(
        os = HostOs.WINDOWS,
        appLauncher = "C:\\Program Files\\Taxilane\\Taxilane.exe",
        home = "C:\\Users\\dev",
        pathFolders = { listOf(folder, "C:\\tools") },
        userBinFolders = emptyList(),
        findTaxilane = { null },
        files = launcherFiles,
        userPath = object : UserPathEntries {
            override suspend fun contains(folder: String) = true
            override suspend fun add(folder: String) = Unit
            override suspend fun remove(folder: String) = Unit
        },
    )

    private fun updatedFrom141() {
        ClaudeCodeHooks(files).install(UserFile(path))
        launcherFiles.others += "C:\\Program Files\\Taxilane\\runtime\\bin\\java.exe"
        launcherFiles.texts["$folder\\taxilane.cmd"] =
            "@\"C:\\Program Files\\Taxilane\\runtime\\bin\\java.exe\" -cp \"C:\\Program Files\\Taxilane\\app\\*\" dev.taxilane.MainKt %*\r\n"
    }

    private fun state() = ClaudeHooksState(
        hooks = ClaudeCodeHooks(files),
        settingsPath = { path },
        tool = tool,
        installNotice = NoticeDismissal({ installDismissed }) { installDismissed = it },
        repairNotice = NoticeDismissal({ repairDismissed }) {
            if (settingsLocked) throw IOException("settings.json is locked")
            repairDismissed = it
        },
    ).also { runBlocking { it.refresh() } }

    private fun ComposeUiTest.show(state: ClaudeHooksState, claudeWithoutState: Boolean) = setContent {
        CompositionLocalProvider(LocalStrings provides EnglishStrings) {
            MaterialTheme { Column { ClaudeHooksNotice(state, claudeWithoutState, os = HostOs.WINDOWS) } }
        }
    }

    @Test
    fun `the repair is offered with no agent detected or with every agent's state known`() = runComposeUiTest {
        updatedFrom141()

        show(state(), claudeWithoutState = false)

        onNodeWithText(EnglishStrings.commandLineToolRepair).assertIsDisplayed()
        onNodeWithText(EnglishStrings.claudeHooksInstall).assertDoesNotExist()
    }

    @Test
    fun `the repair is offered to whoever dismissed the suggestion to install the hooks`() = runComposeUiTest {
        updatedFrom141()
        installDismissed = true

        show(state(), claudeWithoutState = true)

        onNodeWithText(EnglishStrings.commandLineToolRepair).assertIsDisplayed()
    }

    @Test
    fun `the repair is offered when the hooks are outdated too`() = runComposeUiTest {
        updatedFrom141()
        files.writeText(path, """{"hooks":{"Stop":[{"hooks":[{"type":"command","command":"taxilane hook agent-state"}]}]}}""")

        show(state(), claudeWithoutState = false)

        onNodeWithText(EnglishStrings.commandLineToolRepair).assertIsDisplayed()
    }

    @Test
    fun `the notice says why the hooks can't run`() = runComposeUiTest {
        updatedFrom141()

        show(state(), claudeWithoutState = true)

        onNodeWithText(EnglishStrings.claudeHooksRepairMessage).assertIsDisplayed()
        onNodeWithText("The taxilane command is incomplete").assertIsDisplayed()
        onNodeWithText(EnglishStrings.claudeHooksNoticeToolMessage).assertDoesNotExist()
    }

    @Test
    fun `dismissing the repair is remembered until the command works again and keeps the other notice`() = runComposeUiTest {
        updatedFrom141()
        show(state(), claudeWithoutState = false)

        onNodeWithText(EnglishStrings.claudeHooksNoticeDismiss).performClick()

        onNodeWithText(EnglishStrings.commandLineToolRepair).assertDoesNotExist()
        assertTrue(repairDismissed)
        assertFalse(installDismissed)
        val restarted = state()
        assertFalse(restarted.suggestsRepairing)

        runBlocking { restarted.installTool() }
        assertFalse(repairDismissed)
        launcherFiles.texts.remove("$folder\\taxilane")

        assertTrue(state().suggestsRepairing)
    }

    @Test
    fun `hooks that find another command aren't reported as failing and Preferences still offers the repair`() = runComposeUiTest {
        updatedFrom141()
        launcherFiles.others += "C:\\tools\\taxilane"
        val state = state()

        assertFalse(state.suggestsRepairing)
        setContent {
            CompositionLocalProvider(LocalStrings provides EnglishStrings) {
                MaterialTheme { Column { ClaudeHooksSection(state, HostOs.WINDOWS) } }
            }
        }

        onNodeWithText(EnglishStrings.commandLineToolRepair).assertIsDisplayed()
        onNodeWithText(EnglishStrings.commandLineToolNeededByHooks).assertDoesNotExist()
    }

    @Test
    fun `settings that can't be written when the command works again show the error and keep its status`() {
        updatedFrom141()
        repairDismissed = true
        val state = state()
        settingsLocked = true

        runBlocking { state.installTool() }

        assertTrue(state.toolReady)
        assertEquals("settings.json is locked", state.toolReadError?.message)
    }

    @Test
    fun `repairing makes the notice go away`() = runComposeUiTest {
        updatedFrom141()
        val state = state()
        show(state, claudeWithoutState = false)

        onNodeWithText(EnglishStrings.commandLineToolRepair).performClick()
        waitUntil { state.toolReady }

        onNodeWithText(EnglishStrings.commandLineToolRepair).assertDoesNotExist()
    }
}

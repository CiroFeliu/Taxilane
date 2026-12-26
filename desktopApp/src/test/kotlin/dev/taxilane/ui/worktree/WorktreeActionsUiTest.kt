package dev.taxilane.ui.worktree

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.taxilane.HerdrUseCases
import dev.taxilane.ToolUseCases
import dev.taxilane.domain.FakeToolDetector
import dev.taxilane.domain.FakeToolPreferenceRepository
import dev.taxilane.domain.model.DetectedTools
import dev.taxilane.domain.model.HerdrOpening
import dev.taxilane.domain.model.HerdrOutcome
import dev.taxilane.ui.actions.ActionId
import dev.taxilane.ui.actions.PerformAction
import dev.taxilane.ui.components.ErrorFixActions
import dev.taxilane.ui.components.LocalErrorFixActions
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.shell.RecordingClipboard
import dev.taxilane.ui.shell.ToolsPreferences
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class WorktreeActionsUiTest {

    private val repository = FakeWorktreeRepository()
    private val path = "/home/dev/projects/TASK-123"
    private val clipboard = RecordingClipboard()
    private var preferencesOpened = 0
    private var copies = 0
    private lateinit var perform: PerformAction

    private fun ComposeUiTest.showActions(fixes: ErrorFixActions?): ProjectWorktrees {
        val board = uiBoard(listOf(repository))
        waitUntil(timeoutMillis = 5_000) { board.isCatalogLoaded }
        val holder = board.holder(repository.id)!!
        setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard, LocalErrorFixActions provides fixes) {
                perform = rememberWorktreeActions(holder, holder.worktrees.first { it.path == path }, onCopyPath = { copies++ })
            }
        }
        waitForIdle()
        return holder
    }

    private fun ProjectWorktrees.spec(id: ActionId) = actionCatalog(worktrees.first { it.path == path }, EnglishStrings).action(id)

    @Test
    fun `copying the path puts it in the clipboard and says so`() = runComposeUiTest {
        val holder = showActions(fixes = null)

        runOnIdle { perform(holder.spec(ActionId.CopyPath), null) }
        waitUntil { copies == 1 }

        val entry = clipboard.entries.single()!!.nativeClipEntry as Transferable
        assertEquals(path, entry.getTransferData(DataFlavor.stringFlavor))
    }

    @Test
    fun `choosing the default runner opens the preferences when the window offers them`() = runComposeUiTest {
        val holder = showActions(ErrorFixActions(openProjectSettings = {}, openPreferences = { preferencesOpened++ }))

        runOnIdle { perform(holder.spec(ActionId.SetDefaultRunner), null) }

        assertEquals(1, preferencesOpened)
    }

    @Test
    fun `choosing the default runner does nothing without preferences to open`() = runComposeUiTest {
        val holder = showActions(fixes = null)

        runOnIdle { perform(holder.spec(ActionId.SetDefaultRunner), null) }

        assertEquals(0, preferencesOpened)
        assertEquals(0, copies)
    }

    @Test
    fun `the main button is busy while its runner opens the worktree`() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        val preferences = ToolsPreferences(FakeToolPreferenceRepository(), FakeToolDetector(DetectedTools()))
        runBlocking { preferences.refresh() }
        val board = uiBoard(listOf(repository)) { _, useCases ->
            useCases.copy(
                tools = ToolUseCases.NONE.copy(preferences = preferences),
                herdr = HerdrUseCases.NONE.copy(
                    open = { _, _ ->
                        gate.await()
                        Result.success(HerdrOpening(HerdrOutcome.OPENED, "w1:p1", "Claude"))
                    },
                ),
            )
        }
        waitUntil(timeoutMillis = 5_000) { board.isCatalogLoaded }
        val holder = board.holder(repository.id)!!
        val worktree = holder.worktrees.first { it.path == path }
        setContent { MaterialTheme { Box(Modifier.size(900.dp, 200.dp)) { WorktreeActionBar(holder, worktree) } } }
        val primary = holder.actionCatalog(worktree, EnglishStrings).primary
        onNodeWithText(primary.label).assertIsEnabled()

        runOnIdle { holder.perform(worktree, primary.id) }
        waitForIdle()
        onNodeWithText(primary.label).assertIsNotEnabled()
        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate), useUnmergedTree = true).assertExists()

        gate.complete(Unit)
        waitUntil(timeoutMillis = 5_000) { holder.success != null }
        onNodeWithText(primary.label).assertIsEnabled()
    }
}

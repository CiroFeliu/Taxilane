package dev.taxilane.ui.worktree

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.Divergence
import dev.taxilane.domain.model.EmulatorState
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.ThemeMode
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeEmulator
import dev.taxilane.domain.model.WorktreeStatus
import dev.taxilane.ui.components.AgentPhase
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.SpanishStrings
import dev.taxilane.ui.i18n.Strings
import dev.taxilane.ui.theme.AppTheme
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CompactExecutionCellUiTest {

    private val now = Instant.parse("2026-10-16T12:00:00Z")

    private fun model(
        agents: List<RunningAgent>,
        strings: Strings = EnglishStrings,
        emulator: WorktreeEmulator? = null,
        lastCommitAgo: Duration = Duration.ofHours(3),
    ) = worktreeRowModel(
        worktree = Worktree(path = "/home/dev/projects/TASK-1", branch = "feature/TASK-1"),
        status = WorktreeStatusState.Loaded(WorktreeStatus(uncommittedChanges = 0, upstream = null, mainBranch = Divergence(0, 0), lastCommitAt = now.minus(lastCommitAgo))),
        mainBranchName = "develop",
        agents = agents,
        emulator = emulator,
        simulator = null,
        origin = null,
        projectName = null,
        inactiveAfter = Duration.ofDays(3650),
        now = now,
        strings = strings,
    )

    @Composable
    private fun CompactRow(model: WorktreeRowModel) {
        Column(Modifier.width(680.dp)) {
            WorktreeRow(model = model, selected = false, isCopied = false, compact = true, onSelect = {}, onCopyLaunchCommand = {})
        }
    }

    private fun SemanticsNodeInteraction.fitsWidth(): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        return layout.multiParagraph.maxIntrinsicWidth <= layout.size.width
    }

    @Test
    fun `a compact row shows the agent's phase under its icon`() = runComposeUiTest {
        setContent { AppTheme(ThemeMode.LIGHT) { CompactRow(model(listOf(RunningAgent("claude", AgentState.WORKING)))) } }

        val icon = onNodeWithContentDescription("Claude · working", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val phase = onNodeWithTag(AGENT_PHASE_TAG, useUnmergedTree = true)
        phase.assertIsDisplayed()
        assertEquals("working", phase.fetchSemanticsNode().config[SemanticsProperties.Text].single().text)
        val bounds = phase.fetchSemanticsNode().boundsInRoot
        assertTrue(bounds.top >= icon.bottom)
        assertEquals(icon.left, bounds.left)
    }

    @Test
    fun `the longest phase fits whole in the compact execution column`() {
        listOf(EnglishStrings, SpanishStrings).forEach { strings ->
            runComposeUiTest {
                setContent { AppTheme(ThemeMode.LIGHT) { CompactRow(model(listOf(RunningAgent("claude", AgentState.BACKGROUND)), strings)) } }

                assertTrue(onNodeWithTag(AGENT_PHASE_TAG, useUnmergedTree = true).fitsWidth(), strings.agentPhaseName(AgentPhase.BACKGROUND))
            }
        }
    }

    @Test
    fun `a compact row counts the other agents next to the phase`() = runComposeUiTest {
        val agents = listOf(RunningAgent("claude", AgentState.BLOCKED), RunningAgent("codex", AgentState.WORKING))
        setContent { AppTheme(ThemeMode.LIGHT) { CompactRow(model(agents)) } }

        onNodeWithText("needs you", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithText("+1", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `a compact row puts the device icon next to the agent's icon`() = runComposeUiTest {
        val emulator = WorktreeEmulator("emulator-5556", EmulatorState.RUNNING)
        setContent { AppTheme(ThemeMode.LIGHT) { CompactRow(model(listOf(RunningAgent("claude", AgentState.IDLE)), emulator = emulator)) } }

        val agent = onNodeWithContentDescription("Claude · idle", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val device = model(emptyList(), emulator = emulator).execution.device!!
        val icon = onNodeWithContentDescription(device.label, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(agent.center.y, icon.center.y, 1f)
        assertTrue(icon.left >= agent.right)
    }

    @Test
    fun `the longest compact time fits whole in the compact time column`() = runComposeUiTest {
        setContent { AppTheme(ThemeMode.LIGHT) { CompactRow(model(emptyList(), SpanishStrings, lastCommitAgo = Duration.ofDays(364))) } }

        assertTrue(onNodeWithText("12 meses", useUnmergedTree = true).fitsWidth())
    }

    @Test
    fun `a wide row keeps the full agent label and no separate phase`() = runComposeUiTest {
        setContent {
            AppTheme(ThemeMode.LIGHT) {
                Column(Modifier.width(900.dp)) {
                    WorktreeRow(model = model(listOf(RunningAgent("claude", AgentState.WORKING))), selected = false, isCopied = false, onSelect = {}, onCopyLaunchCommand = {})
                }
            }
        }

        onNodeWithText("Claude · working", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithTag(AGENT_PHASE_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `clicking the compact state focuses the agent`() = runComposeUiTest {
        var focused = 0
        val agents = listOf(RunningAgent("claude", AgentState.BLOCKED, "w1:p1", AgentStateSource.HERDR))
        setContent {
            AppTheme(ThemeMode.LIGHT) {
                Column(Modifier.width(680.dp)) {
                    WorktreeRow(
                        model = model(agents),
                        selected = false,
                        isCopied = false,
                        compact = true,
                        onSelect = {},
                        onCopyLaunchCommand = {},
                        onFocusAgent = { focused++ },
                    )
                }
            }
        }

        onNodeWithTag(AGENT_PHASE_TAG, useUnmergedTree = true).performClick()

        assertEquals(1, focused)
    }
}

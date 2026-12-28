package dev.taxilane.ui.worktree

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.taxilane.domain.model.Divergence
import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.SharedWithWorktree
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeStatus
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.SpanishStrings
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class OverlapMarkUiTest {

    private val clean = sharedWith(overlapTask2, "a.kt" to MergeForecast.Clean)
    private val conflict = sharedWith(overlapTask2, "a.kt" to MergeForecast.Conflict)

    private fun model(shared: List<SharedWithWorktree>, changes: Int = 0) = worktreeRowModel(
        worktree = Worktree(overlapTask1.path, overlapTask1.branch),
        status = WorktreeStatusState.Loaded(WorktreeStatus(uncommittedChanges = changes, upstream = Divergence(0, 0), mainBranch = Divergence(2, 0), lastCommitAt = null)),
        mainBranchName = "develop",
        agents = emptyList(),
        emulator = null,
        simulator = null,
        origin = null,
        projectName = null,
        inactiveAfter = Duration.ofDays(3),
        now = Instant.EPOCH,
        strings = EnglishStrings,
        overlap = overlapMark(shared, EnglishStrings),
    )

    @androidx.compose.runtime.Composable
    private fun Row(model: WorktreeRowModel, compact: Boolean = false) {
        WorktreeRow(model = model, selected = false, isCopied = false, compact = compact, onSelect = {}, onCopyLaunchCommand = {})
    }

    @Test
    fun `nothing shared has no mark`() = assertNull(overlapMark(emptyList(), EnglishStrings))

    @Test
    fun `the label names the only other worktree and counts conflicts`() {
        val shared = listOf(
            sharedWith(overlapTask2, "a.kt" to MergeForecast.Conflict, "b.kt" to MergeForecast.Clean, "c.kt" to MergeForecast.Clean),
        )

        assertEquals(OverlapMark("3 files also changed in feature/TASK-2 · 1 would conflict", conflicts = true), overlapMark(shared, EnglishStrings))
        assertEquals("3 archivos cambiados también en feature/TASK-2 · 1 daría conflicto", overlapMark(shared, SpanishStrings)?.label)
    }

    @Test
    fun `a file shared with several worktrees counts once`() {
        val shared = listOf(
            sharedWith(overlapTask2, "a.kt" to MergeForecast.Clean, "b.kt" to MergeForecast.Clean),
            sharedWith(overlapTask3, "a.kt" to MergeForecast.Clean, "b.kt" to MergeForecast.Clean),
        )

        assertEquals(OverlapMark("2 files also changed in 2 other worktrees", conflicts = false), overlapMark(shared, EnglishStrings))
    }

    @Test
    fun `what can't be told doesn't turn the mark into a conflict`() {
        val unknown = sharedWith(overlapTask2, "a.kt" to MergeForecast.GitTooOld("2.38"))
        val label = "1 file also changed in feature/TASK-2 · can't tell whether 1 would conflict"
        assertEquals(OverlapMark(label, conflicts = false), overlapMark(listOf(unknown), EnglishStrings))

        val conflicting = sharedWith(overlapTask3, "a.kt" to MergeForecast.Conflict)
        assertEquals(
            OverlapMark("1 file also changed in 2 other worktrees · 1 would conflict", conflicts = true),
            overlapMark(listOf(conflicting, unknown), EnglishStrings),
        )
    }

    @Test
    fun `a detached worktree is named by its folder`() {
        val shared = listOf(sharedWith(overlapTask2.copy(branch = null), "a.kt" to MergeForecast.Clean))

        assertEquals("1 file also changed in TASK-2", overlapMark(shared, EnglishStrings)?.label)
    }

    @Test
    fun `each form has its own icon, at the same position whatever the changes`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                Column(Modifier.width(900.dp)) {
                    Row(model(listOf(clean)))
                    Row(model(listOf(conflict), changes = 12))
                    Row(model(emptyList(), changes = 12))
                }
            }
        }

        onAllNodesWithTag(SHARED_MARK_TAG, useUnmergedTree = true).assertCountEquals(1)
        onAllNodesWithTag(CONFLICT_MARK_TAG, useUnmergedTree = true).assertCountEquals(1)
        onNodeWithContentDescription("1 file also changed in feature/TASK-2 · 1 would conflict", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(
            onNodeWithTag(SHARED_MARK_TAG, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left,
            onNodeWithTag(CONFLICT_MARK_TAG, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left,
        )
        val cells = onAllNodesWithTag(GitTag, useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot.left to it.size.width }
        assertEquals(1, cells.toSet().size)
    }

    @Test
    fun `the mark is whole in a narrow row with many changes`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                Column {
                    Column(Modifier.width(900.dp)) { Row(model(listOf(clean))) }
                    Column(Modifier.width(480.dp)) { Row(model(listOf(conflict), changes = 123456), compact = true) }
                }
            }
        }

        val whole = onNodeWithTag(SHARED_MARK_TAG, useUnmergedTree = true).fetchSemanticsNode().size
        val mark = onNodeWithTag(CONFLICT_MARK_TAG, useUnmergedTree = true).fetchSemanticsNode()
        val cell = onAllNodesWithTag(GitTag, useUnmergedTree = true).fetchSemanticsNodes().last()
        assertEquals(whole, mark.size)
        assertEquals(cell.boundsInRoot.right, mark.boundsInRoot.right, 1f)
    }
}

package dev.taxilane.ui.worktree

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.domain.model.Divergence
import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.OverlapSkipReason
import dev.taxilane.domain.model.SharedWithWorktree
import dev.taxilane.domain.model.SkippedWorktree
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeStatus
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.describe
import dev.taxilane.ui.worktree.inspector.StatusSection
import dev.taxilane.ui.worktree.inspector.overlapNotice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class SharedFilesUiTest {

    private val worktree = Worktree(overlapTask1.path, overlapTask1.branch)
    private val status = WorktreeStatusState.Loaded(WorktreeStatus(uncommittedChanges = 4, upstream = Divergence(0, 0), mainBranch = null, lastCommitAt = null))

    private fun ComposeUiTest.show(vararg shared: SharedWithWorktree, notice: String? = null) =
        setContent { MaterialTheme { StatusSection(status, "develop", shared.toList(), notice) } }

    private fun ComposeUiTest.topOf(text: String): Float = onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun `files are listed under each worktree with their answer`() = runComposeUiTest {
        show(
            sharedWith(overlapTask3, "core/Engine.kt" to MergeForecast.Conflict),
            sharedWith(overlapTask2, "CHANGELOG.md" to MergeForecast.MergeDriver("union"), "README.md" to MergeForecast.Clean),
        )

        val order = listOf(
            "Also changed in feature/TASK-3",
            "core/Engine.kt",
            "Would conflict",
            "Also changed in feature/TASK-2",
            "CHANGELOG.md",
            "Can't tell if it would conflict: the merge driver union decides",
            "README.md",
        )
        assertEquals(order, order.sortedBy { topOf(it) })
    }

    @Test
    fun `a long list shows ten files and how many more there are`() = runComposeUiTest {
        show(sharedWith(overlapTask2, *(10..23).map { "file$it.kt" to MergeForecast.Clean }.toTypedArray()))

        assertEquals(10, onAllNodesWithText("file", substring = true).fetchSemanticsNodes().size)
        onNodeWithText("4 more; `taxilane overlap` lists them all").assertExists()
    }

    @Test
    fun `the collapsed section counts the shared files once`() = runComposeUiTest {
        show(
            sharedWith(overlapTask2, "a.kt" to MergeForecast.Clean, "b.kt" to MergeForecast.Clean),
            sharedWith(overlapTask3, "a.kt" to MergeForecast.Clean, "c.kt" to MergeForecast.Clean),
        )

        onNodeWithText(EnglishStrings.statusTitle, ignoreCase = true).performClick()

        onNodeWithText("4 changes · 3 shared files").assertIsDisplayed()
    }

    @Test
    fun `without shared files the section doesn't mention them`() = runComposeUiTest {
        show()

        assertEquals(0, onAllNodesWithText("Also changed", substring = true).fetchSemanticsNodes().size)
        onNodeWithText(EnglishStrings.statusTitle, ignoreCase = true).performClick()
        onNodeWithText("4 changes").assertIsDisplayed()
    }

    @Test
    fun `the section says why the overlaps are missing`() = runComposeUiTest {
        show(notice = "Not compared with other worktrees: it has no base")

        onNodeWithText("Not compared with other worktrees: it has no base").assertIsDisplayed()
    }

    @Test
    fun `the notice tells a failed read and a worktree that wasn't compared`() {
        fun skipped(reason: OverlapSkipReason, detail: String? = null) =
            OverlapState.Read(emptyMap(), listOf(SkippedWorktree(worktree.path, worktree.branch, reason, detail)))
        val failed = OverlapState.Failed(IllegalStateException("invalid overlap.ignore"))

        assertEquals(
            "Couldn't check for files shared with other worktrees: ${EnglishStrings.describe(failed.error).summary}",
            overlapNotice(failed, worktree, EnglishStrings),
        )
        assertEquals("Not compared with other worktrees: it has no base", overlapNotice(skipped(OverlapSkipReason.NO_BASE), worktree, EnglishStrings))
        assertEquals(
            "Not compared with other worktrees: its changes couldn't be read: exit code 128",
            overlapNotice(skipped(OverlapSkipReason.READ_FAILED, "exit code 128"), worktree, EnglishStrings),
        )
        assertNull(overlapNotice(skipped(OverlapSkipReason.NO_BASE), Worktree("/home/dev/projects/other", "other"), EnglishStrings))
        assertNull(overlapNotice(failed, worktree.copy(isPrunable = true), EnglishStrings))
        assertNull(overlapNotice(OverlapState.NotRead, worktree, EnglishStrings))
    }
}

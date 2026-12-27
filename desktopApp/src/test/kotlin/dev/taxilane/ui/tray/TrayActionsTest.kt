package dev.taxilane.ui.tray

import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeShellPreferenceRepository
import dev.taxilane.ui.actions.ActionId
import dev.taxilane.ui.actions.OpenTarget
import dev.taxilane.ui.shell.ShellDestination
import dev.taxilane.ui.shell.ShellViewModel
import dev.taxilane.ui.worktree.FakeWorktreeRepository
import dev.taxilane.ui.worktree.WorktreeRef
import dev.taxilane.ui.worktree.uiBoard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrayActionsTest {

    private val repository = FakeWorktreeRepository()
    private val board by lazy { uiBoard(listOf(repository)) }
    private val viewModel = ShellViewModel(FakeProjectRepository(listOf(repository.project)), FakeShellPreferenceRepository())
    private val launches = TrayLaunchWatch()
    private val calls = mutableListOf<String>()
    private val worktree = WorktreeRef(repository.id, repository.worktrees.first().first)

    @BeforeTest
    fun loadOnTheSpot() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun restoreMain() {
        Dispatchers.resetMain()
    }

    private fun run(action: TrayAction) = runTrayAction(
        action,
        viewModel,
        board,
        launches,
        TrayAppActions(showMainWindow = { calls += "window" }, openPreferences = { calls += "preferences" }, quit = { calls += "quit" }),
    )

    @Test
    fun `the window, the preferences and quitting go to the app`() {
        run(TrayAction.ShowWindow)
        run(TrayAction.Preferences)
        run(TrayAction.Quit)

        assertEquals(listOf("window", "preferences", "quit"), calls)
    }

    @Test
    fun `a new worktree opens its dialog where the user is or in the view of all worktrees`() {
        viewModel.selectAll()
        run(TrayAction.NewWorktree)
        assertTrue(board.isCreateDialogOpen)
        assertEquals(listOf("window"), calls)
        board.dismissCreateDialog()

        viewModel.editProject(repository.project)
        assertFalse(viewModel.canCreateWorktree)
        run(TrayAction.NewWorktree)
        assertTrue(board.isCreateDialogOpen)
        assertEquals(ShellDestination.All(), viewModel.destination)
    }

    @Test
    fun `a project opens its worktrees and one that is gone only shows the window`() {
        viewModel.selectAll()
        run(TrayAction.OpenProject("gone"))
        assertEquals(ShellDestination.All(), viewModel.destination)

        run(TrayAction.OpenProject(repository.id))
        assertEquals(ShellDestination.All(projectFilter = repository.id), viewModel.destination)
        assertEquals(listOf("window", "window"), calls)
    }

    @Test
    fun `a worktree is selected among all of them`() {
        run(TrayAction.ShowWorktree(worktree))

        assertEquals(ShellDestination.All(), viewModel.destination)
        assertEquals(worktree.path, board.selectedWorktree?.worktree?.path)
    }

    @Test
    fun `an action runs on its worktree and its failure is noticed`() {
        run(TrayAction.Run(worktree, ActionId.Open(OpenTarget.FOLDER)))

        assertTrue(board.actionErrors.containsKey(worktree))
        assertEquals(listOf(worktree), launches.failures(board.actionErrors))
        assertEquals(emptyList(), calls)
    }
}

package dev.taxilane.ui.tray

import dev.taxilane.ui.shell.ShellDestination
import dev.taxilane.ui.shell.ShellViewModel
import dev.taxilane.ui.worktree.WorktreeBoard

class TrayAppActions(val showMainWindow: () -> Unit, val openPreferences: () -> Unit, val quit: () -> Unit)

fun runTrayAction(
    action: TrayAction,
    viewModel: ShellViewModel,
    board: WorktreeBoard,
    launches: TrayLaunchWatch,
    app: TrayAppActions,
) {
    when (action) {
        TrayAction.ShowWindow -> app.showMainWindow()
        TrayAction.NewWorktree -> {
            app.showMainWindow()
            if (viewModel.canCreateWorktree) board.openCreateDialog() else viewModel.navigate(ShellDestination.All()) { board.openCreateDialog() }
        }
        is TrayAction.OpenProject -> {
            app.showMainWindow()
            viewModel.projects.firstOrNull { it.id == action.projectId }?.let(viewModel::selectProject)
        }
        is TrayAction.ShowWorktree -> {
            app.showMainWindow()
            viewModel.navigate(ShellDestination.All()) { board.revealInAllWorktrees(action.ref) }
        }
        is TrayAction.Run -> {
            launches.started(action.ref, board.actionErrors[action.ref])
            board.perform(action.ref, action.id)
        }
        TrayAction.Preferences -> app.openPreferences()
        TrayAction.Quit -> app.quit()
    }
}

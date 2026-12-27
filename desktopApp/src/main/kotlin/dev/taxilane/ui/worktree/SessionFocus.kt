package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.OrcaOutcome
import dev.taxilane.domain.model.OrcaPane
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.Worktree
import dev.taxilane.ui.actions.OpenTarget

fun ProjectWorktrees.focusAgent(worktree: Worktree): Boolean {
    val target = agentFocusTarget(agents.orEmpty()[worktree.path].orEmpty()) ?: return false
    focus(worktree, target)
    return true
}

fun ProjectWorktrees.focus(worktree: Worktree, target: AgentFocusTarget) {
    val herdrPane = target.herdrPaneId
    val orcaPane = target.orcaPane
    when {
        herdrPane != null -> focusInHerdr(worktree, target.agent, herdrPane)
        target.runner == RunnerId.HERDR_APP -> openInHerdrApp(worktree, terminal = target.herdrAppTerminal)
        orcaPane != null -> focusInOrca(worktree, orcaPane)
        else -> openInOrca(worktree)
    }
}

private fun ProjectWorktrees.focusInHerdr(worktree: Worktree, agent: String, pane: String) {
    if (worktree.path in openingInHerdr) return
    onUsed(worktree.path)
    inHerdr(worktree) { focusHerdrPane(agent, pane) }
}

private fun ProjectWorktrees.focusInOrca(worktree: Worktree, pane: OrcaPane) {
    if (worktree.path in openingInOrca) return
    onUsed(worktree.path)
    openings.open(OpenTarget.ORCA, worktree.path) {
        useCases.orca.focus(pane).map { WorktreeSuccess.OpenedInOrca(worktree.path, OrcaOutcome.FOCUSED, devicesSkipped = false) }
    }
}

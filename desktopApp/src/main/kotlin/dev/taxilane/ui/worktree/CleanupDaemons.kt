package dev.taxilane.ui.worktree

import dev.taxilane.GradleUseCases
import dev.taxilane.MavenUseCases
import dev.taxilane.domain.model.DaemonStopReport
import dev.taxilane.domain.model.GradleDaemon
import dev.taxilane.domain.model.MavenDaemon
import dev.taxilane.domain.model.MavenDaemonStopReport
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.usecase.idleDaemonsOfRemovedWorktrees
import dev.taxilane.domain.usecase.idleMavenDaemonsOfRemovedWorktrees

internal suspend fun GradleUseCases.stopDaemonsOfRemovedWorktrees(daemons: List<GradleDaemon>, listed: List<Worktree>, removed: List<String>): DaemonStopReport? {
    val pids = idleDaemonsOfRemovedWorktrees(daemons, listed, removed)
    if (pids.isEmpty()) return null
    return stopDaemons(pids).getOrNull()
}

internal suspend fun MavenUseCases.stopDaemonsOfRemovedWorktrees(daemons: List<MavenDaemon>, listed: List<Worktree>, removed: List<String>): MavenDaemonStopReport? {
    val pids = idleMavenDaemonsOfRemovedWorktrees(daemons, listed, removed)
    if (pids.isEmpty()) return null
    return stopDaemons(pids).getOrNull()
}

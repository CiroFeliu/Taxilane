package dev.taxilane.ui.worktree

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.io.ShellPreferenceRepository

class ExpandedSessions(private val preferences: ShellPreferenceRepository) {

    private var paths by mutableStateOf(preferences.loadExpandedSessions())

    operator fun contains(path: String): Boolean = path in paths

    fun toggle(path: String, existing: Set<String>?) {
        val toggled = if (path in paths) paths - path else paths + path
        paths = if (existing == null) toggled else toggled intersect existing
        preferences.saveExpandedSessions(paths)
    }
}

fun WorktreeBoard.toggleSessions(path: String) {
    val holders = projects.mapNotNull { holder(it.id) }
    val listed = holders.flatMap { it.worktrees }.map { it.path }.toSet()
    expandedSessions.toggle(path, listed.takeIf { holders.all { holder -> holder.hasLoaded && holder.listFailure == null } })
}

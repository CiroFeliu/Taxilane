package dev.taxilane.ui.worktree

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.model.GroupRunnerOpening
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.WorktreeGroup
import dev.taxilane.ui.multirepo.MultirepoNotice
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GroupOpenings(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val openGroup: suspend (RunnerId, WorktreeGroup) -> Result<List<GroupRunnerOpening>>,
    private val onNotice: (MultirepoNotice?) -> Unit,
) {
    var opening by mutableStateOf<Map<RunnerId, Set<String>>>(emptyMap())
        private set

    fun of(runner: RunnerId): Set<String> = opening[runner].orEmpty()

    fun open(runner: RunnerId, group: ChangeGroup, worktrees: WorktreeGroup) {
        if (group.branch in of(runner)) return
        mark(runner, group.branch, true)
        val members = group.members
        scope.launch {
            try {
                withContext(ioDispatcher) { openGroup(runner, worktrees) }
                    .onSuccess { openings ->
                        openings.forEach { opening ->
                            members.firstOrNull { it.entry.worktree.path == opening.path }?.let { it.entry.holder.showOpenResult(opening.path, opening.result) }
                        }
                        val outcomes = openings.mapNotNull { opening -> opening.result.getOrNull()?.let { opening.alias to it.outcome } }
                        val withoutDevices = openings.filter { it.result.getOrNull()?.devicesSkipped == true }.map { it.alias }
                        val failures = openings.mapNotNull { it.result.exceptionOrNull() }
                        onNotice(
                            when {
                                outcomes.isNotEmpty() -> MultirepoNotice.GroupOpened(group.title, outcomes, withoutDevices, runner)
                                failures.isNotEmpty() -> MultirepoNotice.Failed(failures.first())
                                else -> null
                            },
                        )
                    }
                    .onFailure { onNotice(MultirepoNotice.Failed(it)) }
            } finally {
                mark(runner, group.branch, false)
            }
        }
    }

    private fun mark(runner: RunnerId, branch: String, busy: Boolean) {
        val branches = of(runner).let { if (busy) it + branch else it - branch }
        opening = opening + (runner to branches)
    }
}

package dev.taxilane.ui.worktree

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.time.Duration

class OverlapReads(private val scope: CoroutineScope) {
    private var reading: Job? = null

    fun readNextDue(projects: List<ProjectOverlaps>, interval: Duration) {
        if (reading?.isActive == true) return
        val next = projects.filter { it.isDue(interval) }.minByOrNull { it.lastReadAt } ?: return
        reading = scope.launch { next.read() }
    }
}

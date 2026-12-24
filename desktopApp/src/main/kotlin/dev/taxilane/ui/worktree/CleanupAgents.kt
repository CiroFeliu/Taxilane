package dev.taxilane.ui.worktree

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.usecase.AgentDetection

internal suspend fun List<ProjectWorktrees>.cleanUp(options: CleanupOptions, only: Set<String>?): WorktreeSuccess.CleanedUp? {
    val detections = map { it to it.detectForCleanup() }
    if (detections.any { (_, detection) -> detection.scanTimedOut }) return null
    return detections.mapNotNull { (holder, detection) -> holder.cleanUp(options, only, detection) }.reduceOrNull { total, next -> total + next }
}

class CleanupAgents {

    private var lastScanned by mutableStateOf<Map<String, List<RunningAgent>>>(emptyMap())
    private var scanFailed by mutableStateOf(false)
    var isUncheckedNoticeShown by mutableStateOf(false)
        private set

    fun record(detection: AgentDetection) {
        scanFailed = detection.scanFailure != null
        if (!scanFailed) lastScanned = detection.agents
    }

    fun known(reported: Map<String, List<RunningAgent>>?): Map<String, List<RunningAgent>> {
        val running = reported.orEmpty().filterValues { it.isNotEmpty() }
        return if (scanFailed) lastScanned + running else running
    }

    fun showNoticeWhenFailed(detection: AgentDetection) {
        isUncheckedNoticeShown = detection.scanFailure != null
    }

    fun dismissUncheckedNotice() {
        isUncheckedNoticeShown = false
    }
}

package dev.taxilane.ui.worktree

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.model.WorktreeGroup as BranchGroup
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.usecase.AgentDetection
import dev.taxilane.domain.usecase.GroupKept
import dev.taxilane.domain.usecase.GroupKeptReason
import dev.taxilane.ui.i18n.Strings

internal suspend fun List<ProjectWorktrees>.cleanUp(options: CleanupOptions, only: Set<String>?): WorktreeSuccess.CleanedUp? {
    forEach { it.cleanupAgents.dismissKeptGroup() }
    return try {
        cleanUpChecked(options, only)
    } finally {
        forEach { it.settleHeldAgents() }
    }
}

private fun ProjectWorktrees.settleHeldAgents() {
    val held = cleanupAgents.release()
    if (held.isNotEmpty()) applyAgents(held + agents.orEmpty().filterValues { it.isNotEmpty() })
}

private suspend fun List<ProjectWorktrees>.cleanUpChecked(options: CleanupOptions, only: Set<String>?): WorktreeSuccess.CleanedUp? {
    if (only != null) forEach { it.rereadStatuses(only) }
    val detections = map { holder -> holder to holder.detectForCleanup().also(holder::recordChecked) }
    if (detections.any { (_, detection) -> detection.scanTimedOut }) return null
    val kept = if (only == null) null else firstNotNullOfOrNull { it.keptOf(only) }
    if (kept != null) {
        detections.forEach { (holder, detection) -> holder.cleanupAgents.showNoticeWhenFailed(detection) }
        kept.holder.cleanupAgents.showKeptGroup(kept)
    }
    val removable = if (kept == null) detections else emptyList()
    return removable.mapNotNull { (holder, detection) ->
        val keptLate = if (only == null) null else holder.keptOf(only)
        keptLate?.let { holder.cleanupAgents.showKeptGroup(it.copy(othersRemoved = true)) }
        holder.cleanUp(options, only, detection)
    }.reduceOrNull { total, next -> total + next }
}

private fun ProjectWorktrees.recordChecked(detection: AgentDetection) {
    if (detection.scanTimedOut) return
    cleanupAgents.record(detection)
    cleanupAgents.hold(detection)
    detection.reported?.let(::applyAgents)
}

private fun ProjectWorktrees.keptOf(group: Set<String>): KeptGroup? {
    val worktree = worktrees.firstOrNull { it.path in group && it !in cleanupCandidates } ?: return null
    val repository = (worktrees.firstOrNull { it.isMain } ?: worktree).path.substringAfterLast('/')
    val kept = if (worktree.isLocked) null else GroupKept(BranchGroup(worktree.branch.orEmpty(), emptyList()), repository, keptReasonOf(worktree), agentsKeeping(worktree))
    return KeptGroup(this, repository, kept)
}

private fun ProjectWorktrees.agentsKeeping(worktree: Worktree): List<RunningAgent> = cleanupKeptForRunningAgent[worktree].orEmpty()

private fun ProjectWorktrees.keptReasonOf(worktree: Worktree): GroupKeptReason {
    val status = (statuses[worktree.path] as? WorktreeStatusState.Loaded)?.status
    return when {
        agentsKeeping(worktree).isNotEmpty() -> GroupKeptReason.AGENT_RUNNING
        status == null -> GroupKeptReason.STATUS_UNAVAILABLE
        status.uncommittedChanges > 0 -> GroupKeptReason.UNCOMMITTED_CHANGES
        else -> GroupKeptReason.NOT_MERGED
    }
}

data class KeptGroup(val holder: ProjectWorktrees, val repository: String, val kept: GroupKept?, val othersRemoved: Boolean = false) {
    fun describe(strings: Strings): String {
        val reason = if (kept == null) "$repository · ${strings.locked}" else kept.describe(strings)
        return if (othersRemoved) strings.groupKeptPartly(reason) else strings.groupKeptWhole(reason)
    }
}

class CleanupAgents {

    private var lastScanned by mutableStateOf<Map<String, List<RunningAgent>>>(emptyMap())
    private var scanFailed by mutableStateOf(false)
    private var held by mutableStateOf<Map<String, List<RunningAgent>>>(emptyMap())
    private var heldWasScanned = false
    var isUncheckedNoticeShown by mutableStateOf(false)
        private set
    var keptGroup by mutableStateOf<KeptGroup?>(null)
        private set
    val hasNotice: Boolean
        get() = isUncheckedNoticeShown || keptGroup != null

    fun record(detection: AgentDetection) {
        scanFailed = detection.scanFailure != null
        if (!scanFailed) lastScanned = detection.agents
    }

    fun known(reported: Map<String, List<RunningAgent>>?): Map<String, List<RunningAgent>> {
        val running = reported.orEmpty().filterValues { it.isNotEmpty() }
        val current = if (scanFailed) lastScanned + running else running
        return held + current.filterValues { it.isNotEmpty() }
    }

    fun hold(detection: AgentDetection) {
        held = detection.agents.filterValues { it.isNotEmpty() }
        heldWasScanned = detection.scanFailure == null
    }

    fun release(): Map<String, List<RunningAgent>> {
        val released = held
        if (heldWasScanned) lastScanned = released + lastScanned.filterValues { it.isNotEmpty() }
        held = emptyMap()
        return released
    }

    fun showNoticeWhenFailed(detection: AgentDetection) {
        isUncheckedNoticeShown = detection.scanFailure != null
    }

    fun dismissUncheckedNotice() {
        isUncheckedNoticeShown = false
    }

    fun showKeptGroup(group: KeptGroup) {
        keptGroup = group
    }

    fun dismissKeptGroup() {
        keptGroup = null
    }
}

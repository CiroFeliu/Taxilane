package dev.taxilane.domain.model

import java.time.Instant

enum class DaemonKind { GRADLE, KOTLIN }

sealed interface DaemonState {
    data object Busy : DaemonState
    data class Held(val sessionEnded: Boolean) : DaemonState
    data class Idle(val since: Instant) : DaemonState
    data object Unknown : DaemonState
    data object Untracked : DaemonState

    val isRunningBuild: Boolean get() = this !is Idle && this !is Held
}

data class DaemonProcess(
    val pid: Long,
    val kind: DaemonKind,
    val gradleVersion: String?,
    val residentMemoryBytes: Long,
    val lastBuildDirectory: String?,
    val state: DaemonState,
    val holder: HoldingBuild? = null,
    val connectedDaemons: List<Long> = emptyList(),
)

data class HoldingBuild(
    val directory: String,
    val startedAt: Instant?,
    val client: GradleClient?,
)

data class GradleClient(
    val pid: Long,
    val tasks: List<String>,
    val ancestors: List<Long> = emptyList(),
    val session: AgentSessionRef? = null,
    val orphaned: Boolean = false,
)

data class AgentSessionRef(
    val sessionId: String,
    val agent: String,
    val worktreePath: String,
)

sealed interface DaemonOwner {
    data class Worktree(val path: String) : DaemonOwner
    data object RemovedWorktree : DaemonOwner
    data object OtherProject : DaemonOwner
}

data class GradleDaemon(
    val process: DaemonProcess,
    val owner: DaemonOwner?,
    val sharedOwners: List<String> = emptyList(),
) {
    val pid: Long get() = process.pid
}

enum class DaemonKeptReason { BUSY, HELD, STATE_UNKNOWN, BUILD_RUNNING }

data class KeptDaemon(val pid: Long, val kind: DaemonKind, val reason: DaemonKeptReason)

data class DaemonStopFailure(val pid: Long, val detail: String)

data class DaemonStopReport(
    val stopped: List<DaemonProcess> = emptyList(),
    val kept: List<KeptDaemon> = emptyList(),
    val notDaemons: List<Long> = emptyList(),
    val failures: List<DaemonStopFailure> = emptyList(),
)

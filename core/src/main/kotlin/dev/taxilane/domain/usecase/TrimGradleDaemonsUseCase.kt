package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.DaemonKind
import dev.taxilane.domain.model.DaemonProcess
import dev.taxilane.domain.model.DaemonState
import dev.taxilane.domain.model.KeptDaemon
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.runSuspendCatching

data class GradleTrim(
    val limit: Int?,
    val stopped: List<DaemonProcess> = emptyList(),
    val kept: List<KeptDaemon> = emptyList(),
    val remaining: Int = 0,
)

class TrimGradleDaemonsUseCase(
    private val listDaemons: ListGradleDaemonsUseCase,
    private val stopDaemons: StopGradleDaemonsUseCase,
    private val limits: ResolveResourceLimitsUseCase,
) {
    suspend operator fun invoke(worktrees: List<Worktree>? = null): Result<GradleTrim> = runSuspendCatching {
        val limit = limits().gradleDaemons
        val daemons = listDaemons(worktrees).getOrThrow().map { it.process }
        val ended = daemons.count { it.state == DaemonState.Held(sessionEnded = true) }
        val overLimit = limit?.let { daemons.size - it } ?: 0
        val candidates = trimOrder(daemons).take(maxOf(ended, overLimit))
        if (candidates.isEmpty()) return@runSuspendCatching GradleTrim(limit, remaining = daemons.size)
        val report = stopDaemons(candidates.map { it.pid }).getOrThrow()
        GradleTrim(limit, report.stopped, report.kept, daemons.size - report.stopped.size)
    }
}

internal fun trimOrder(daemons: List<DaemonProcess>): List<DaemonProcess> {
    val gradle = daemons.filter { it.kind == DaemonKind.GRADLE }
    val ended = gradle.filter { it.state == DaemonState.Held(sessionEnded = true) }
    val buildRunning = gradle.any { it.state.isRunningBuild }
    val kotlin = if (buildRunning) emptyList() else daemons.filter { it.kind == DaemonKind.KOTLIN }
    val idle = gradle.filter { it.state is DaemonState.Idle }.sortedBy { (it.state as DaemonState.Idle).since }
    return ended + kotlin + idle
}

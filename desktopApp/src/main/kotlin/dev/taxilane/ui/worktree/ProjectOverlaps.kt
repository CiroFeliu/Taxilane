package dev.taxilane.ui.worktree

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.model.SharedWithWorktree
import dev.taxilane.domain.model.SkippedWorktree
import dev.taxilane.domain.model.WorktreeOverlap
import dev.taxilane.domain.model.sharedByWorktree
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.toJavaDuration
import java.time.Duration as JavaDuration

sealed interface OverlapState {
    data object NotRead : OverlapState
    data class Read(val shared: Map<String, List<SharedWithWorktree>>, val skipped: List<SkippedWorktree>) : OverlapState
    data class Failed(val error: Throwable) : OverlapState
}

class ProjectOverlaps(
    private val readOverlap: suspend () -> Result<WorktreeOverlap>,
    private val clock: () -> Instant,
    private val dispatcher: CoroutineDispatcher,
) {
    var state by mutableStateOf<OverlapState>(OverlapState.NotRead)
        private set
    var lastReadAt: Instant = Instant.EPOCH
        private set
    private var lastReadTook = JavaDuration.ZERO
    private var isStale = false
    private var skipsWait = false
    private var reading: Job? = null

    fun markStale() {
        isStale = true
    }

    fun readSoon() {
        isStale = true
        skipsWait = true
    }

    fun isDue(interval: Duration): Boolean {
        val wait = maxOf(interval.toJavaDuration(), minOf(lastReadTook.multipliedBy(WAIT_PER_READ_TIME), MAX_WAIT))
        return isStale && (skipsWait || clock() >= lastReadAt + wait)
    }

    suspend fun read() = coroutineScope {
        reading = coroutineContext.job
        isStale = false
        skipsWait = false
        val startedAt = clock()
        try {
            state = withContext(dispatcher) {
                readOverlap().fold(
                    onSuccess = { OverlapState.Read(it.sharedByWorktree(), it.skipped) },
                    onFailure = { OverlapState.Failed(it) },
                )
            }
            lastReadAt = clock()
            lastReadTook = JavaDuration.between(startedAt, lastReadAt)
        } catch (cancelled: CancellationException) {
            isStale = true
            throw cancelled
        }
    }

    suspend fun stopReading() {
        reading?.cancelAndJoin()
    }

    fun sharedOf(path: String): List<SharedWithWorktree> = (state as? OverlapState.Read)?.shared?.get(path).orEmpty()

    private companion object {
        const val WAIT_PER_READ_TIME = 10L
        val MAX_WAIT: JavaDuration = JavaDuration.ofMinutes(10)
    }
}

package dev.taxilane

import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

class WorkEndedOnExit(onExit: (Thread) -> Unit = Runtime.getRuntime()::addShutdownHook) {
    private val running = ConcurrentHashMap.newKeySet<Job>()

    init {
        onExit(Thread(::end))
    }

    suspend fun <T> run(work: suspend () -> T): T = coroutineScope {
        val job = coroutineContext.job
        running += job
        try {
            work()
        } finally {
            running -= job
        }
    }

    private fun end() {
        val jobs = running.toList()
        jobs.forEach { it.cancel() }
        runBlocking { withTimeoutOrNull(MAX_WAIT) { jobs.joinAll() } }
    }

    private companion object {
        val MAX_WAIT = 3.seconds
    }
}

package dev.taxilane.cli

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.usecase.ReadGitMetadataFingerprintUseCase
import kotlinx.serialization.json.JsonObject
import java.io.PrintStream
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private val FULL_READ_AGE = 1.minutes

internal class WatchedRead<T : Any>(private val isComplete: (T) -> Boolean) {
    private class Done<T>(val value: T, val fingerprint: List<Pair<String, Long>>, val startedAt: TimeMark)

    private var last: Done<T>? = null

    suspend fun refresh(fingerprint: List<Pair<String, Long>>, clock: TimeSource, read: suspend () -> T): T {
        val previous = last
        if (previous != null && canReuse(previous, fingerprint)) return previous.value
        val startedAt = clock.markNow()
        return read().also { last = Done(it, fingerprint, startedAt) }
    }

    private fun canReuse(previous: Done<T>, fingerprint: List<Pair<String, Long>>): Boolean =
        isComplete(previous.value) && fingerprint.isNotEmpty() && fingerprint == previous.fingerprint && previous.startedAt.elapsedNow() < FULL_READ_AGE
}

internal class WatchOutput(private val out: Appendable, private val pause: suspend (Long) -> Unit) {

    inner class Document {
        private var last: String? = null

        fun print(json: JsonObject) {
            val line = json.compact()
            if (line == last) return
            out.append(line).append('\n')
            last = line
        }
    }

    suspend fun repeat(intervalSeconds: Int, check: suspend () -> Unit): Int {
        while (true) {
            check()
            if ((out as? PrintStream)?.checkError() == true) return TaxilaneCli.EXIT_OK
            pause(intervalSeconds * MILLIS_PER_SECOND)
        }
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
    }
}

internal suspend fun gitFingerprint(config: ProjectConfig, fileManager: FileManager): List<Pair<String, Long>> =
    ReadGitMetadataFingerprintUseCase(config, fileManager)().getOrElse { emptyList() }

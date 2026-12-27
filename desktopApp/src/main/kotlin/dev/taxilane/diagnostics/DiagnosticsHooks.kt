package dev.taxilane.diagnostics

import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.DiagnosticKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

fun unhandledEntry(error: Throwable): DiagnosticEntry =
    DiagnosticEntry(Instant.now(), DiagnosticKind.UNHANDLED_ERROR, error.toString(), error.stackTraceToString())

fun diagnosticsExceptionHandler(log: DiagnosticsLog): CoroutineExceptionHandler =
    CoroutineExceptionHandler { _, error ->
        if (error !is CancellationException) log.record(unhandledEntry(error))
    }

fun installUncaughtExceptionLogging(log: DiagnosticsLog) {
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
        log.record(unhandledEntry(error))
        previous?.uncaughtException(thread, error)
    }
}

fun installDiagnostics(log: DiagnosticsLog, post: (Runnable) -> Unit, freezeThreshold: Duration = 2.seconds): UiFreezeWatchdog {
    installUncaughtExceptionLogging(log)
    var uiThread: Thread? = null
    post(Runnable { uiThread = Thread.currentThread() })
    return UiFreezeWatchdog(log, post, uiThread = { uiThread }, threshold = freezeThreshold).apply { start() }
}

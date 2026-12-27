package dev.taxilane.diagnostics

import kotlin.time.Duration.Companion.milliseconds
import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlin.coroutines.EmptyCoroutineContext
import dev.taxilane.domain.model.DiagnosticKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiagnosticsHooksTest {

    @Test
    fun `an unhandled error in a scope reaches the log with its stack trace`() = runBlocking {
        val log = FakeDiagnosticsLog()
        val job = Job()
        val scope = CoroutineScope(job + diagnosticsExceptionHandler(log))

        scope.launch { throw IllegalStateException("boom") }.join()

        val entry = log.entries.single()
        assertEquals(DiagnosticKind.UNHANDLED_ERROR, entry.kind)
        assertEquals("java.lang.IllegalStateException: boom", entry.message)
        assertTrue(entry.stackTrace.orEmpty().contains("DiagnosticsHooksTest"))
    }

    @Test
    fun `a cancelled scope is not recorded as an error`() = runBlocking {
        val log = FakeDiagnosticsLog()
        val scope = CoroutineScope(Job() + diagnosticsExceptionHandler(log))

        scope.launch { kotlinx.coroutines.awaitCancellation() }.also { it.cancel() }.join()

        assertTrue(log.entries.isEmpty())
    }

    @Test
    fun `a cancellation that reaches the handler isn't recorded`() {
        val log = FakeDiagnosticsLog()

        diagnosticsExceptionHandler(log).handleException(EmptyCoroutineContext, CancellationException("cancelled"))

        assertTrue(log.entries.isEmpty())
    }

    @Test
    fun `an uncaught error is recorded and still reaches the previous handler`() {
        val original = Thread.getDefaultUncaughtExceptionHandler()
        try {
            val log = FakeDiagnosticsLog()
            val passed = mutableListOf<Throwable>()
            val error = IllegalStateException("boom")
            Thread.setDefaultUncaughtExceptionHandler(null)
            installUncaughtExceptionLogging(log)
            Thread.getDefaultUncaughtExceptionHandler().uncaughtException(Thread.currentThread(), error)
            Thread.setDefaultUncaughtExceptionHandler { _, thrown -> passed += thrown }
            installUncaughtExceptionLogging(log)
            Thread.getDefaultUncaughtExceptionHandler().uncaughtException(Thread.currentThread(), error)

            assertEquals(2, log.entries.size)
            assertEquals(listOf<Throwable>(error), passed)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(original)
        }
    }

    @Test
    fun `the app's diagnostics record nothing while the interface answers`() {
        val original = Thread.getDefaultUncaughtExceptionHandler()
        val log = FakeDiagnosticsLog()
        val watchdog = installDiagnostics(log, Runnable::run)
        try {
            Thread.sleep(600)

            assertTrue(log.entries.isEmpty())
        } finally {
            watchdog.stop()
            Thread.setDefaultUncaughtExceptionHandler(original)
        }
    }

    @Test
    fun `the app's diagnostics watch the interface thread for freezes`() {
        val original = Thread.getDefaultUncaughtExceptionHandler()
        val queue = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "fake-ui").apply { isDaemon = true } }
        val log = FakeDiagnosticsLog()
        val watchdog = installDiagnostics(log, queue::execute, freezeThreshold = 300.milliseconds)
        try {
            repeat(3) { queue.execute { Thread.sleep(1_000) } }
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20)
            while (log.entries.isEmpty() && System.nanoTime() < deadline) Thread.sleep(20)

            assertTrue(log.entries.single().stackTrace.orEmpty().contains("sleep"))
        } finally {
            watchdog.stop()
            queue.shutdownNow()
            Thread.setDefaultUncaughtExceptionHandler(original)
        }
    }
}

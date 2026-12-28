package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.OverlapSkipReason
import dev.taxilane.domain.model.SkippedWorktree
import dev.taxilane.domain.model.WorktreeOverlap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class ProjectOverlapsTest {

    private var now = Instant.parse("2026-10-19T10:00:00Z")
    private val interval = 30.seconds
    private var result: suspend () -> Result<WorktreeOverlap> = { Result.success(overlapOf("a.kt")) }

    private fun TestScope.overlaps() = ProjectOverlaps({ result() }, { now }, StandardTestDispatcher(testScheduler))

    @Test
    fun `nothing is due until something is read again`() = runTest {
        val overlaps = overlaps()

        assertFalse(overlaps.isDue(interval))
        assertEquals(emptyList(), overlaps.sharedOf(overlapTask1.path))
        overlaps.markStale()
        assertTrue(overlaps.isDue(interval))
        overlaps.read()

        now = now.plusSeconds(600)
        assertFalse(overlaps.isDue(interval))
        assertEquals(listOf(sharedWith(overlapTask2, "a.kt" to MergeForecast.Clean)), overlaps.sharedOf(overlapTask1.path))
        assertEquals(emptyList(), overlaps.sharedOf(overlapTask3.path))
    }

    @Test
    fun `the next read waits the interval from the end of the last one`() = runTest {
        val overlaps = overlaps()
        overlaps.markStale()
        overlaps.read()
        overlaps.markStale()

        now = now.plusSeconds(29)
        assertFalse(overlaps.isDue(interval))
        now = now.plusSeconds(1)
        assertTrue(overlaps.isDue(interval))
    }

    @Test
    fun `a slow read makes the next one wait ten times as long`() = runTest {
        result = {
            now = now.plusSeconds(12)
            Result.success(overlapOf("a.kt"))
        }
        val overlaps = overlaps()
        overlaps.markStale()
        overlaps.read()
        overlaps.markStale()

        now = now.plusSeconds(119)
        assertFalse(overlaps.isDue(interval))
        now = now.plusSeconds(1)
        assertTrue(overlaps.isDue(interval))
    }

    @Test
    fun `a read that spans a sleep of the machine doesn't stop the marks for more than ten minutes`() = runTest {
        result = {
            now = now.plusSeconds(8 * 3600)
            Result.success(overlapOf("a.kt"))
        }
        val overlaps = overlaps()
        overlaps.markStale()
        overlaps.read()
        overlaps.markStale()

        now = now.plusSeconds(599)
        assertFalse(overlaps.isDue(interval))
        now = now.plusSeconds(1)
        assertTrue(overlaps.isDue(interval))
    }

    @Test
    fun `a stopped read keeps the last marks and is due again`() = runTest {
        val overlaps = overlaps()
        overlaps.stopReading()
        overlaps.markStale()
        overlaps.read()
        var ended = false
        result = { try { awaitCancellation() } finally { ended = true } }
        overlaps.readSoon()
        val reading = launch { overlaps.read() }
        runCurrent()

        overlaps.stopReading()

        assertTrue(ended && reading.isCompleted)
        assertEquals("a.kt", overlaps.sharedOf(overlapTask1.path).single().files.single().path)
        now = now.plusSeconds(30)
        assertTrue(overlaps.isDue(interval))
    }

    @Test
    fun `reloading skips the wait once`() = runTest {
        val overlaps = overlaps()
        overlaps.markStale()
        overlaps.read()

        overlaps.readSoon()
        assertTrue(overlaps.isDue(interval))
        overlaps.read()
        overlaps.markStale()
        assertFalse(overlaps.isDue(interval))
    }

    @Test
    fun `a change or a reload during a read isn't lost, and the last marks stay meanwhile`() = runTest {
        val overlaps = overlaps()
        overlaps.markStale()
        overlaps.read()
        val gate = CompletableDeferred<Unit>()
        result = {
            gate.await()
            Result.success(overlapOf("b.kt"))
        }
        overlaps.readSoon()
        val reading = launch { overlaps.read() }
        runCurrent()

        assertEquals("a.kt", overlaps.sharedOf(overlapTask1.path).single().files.single().path)
        overlaps.readSoon()
        gate.complete(Unit)
        reading.join()

        assertEquals("b.kt", overlaps.sharedOf(overlapTask1.path).single().files.single().path)
        assertTrue(overlaps.isDue(interval))
    }

    @Test
    fun `a failed read drops the marks and keeps the reason`() = runTest {
        val overlaps = overlaps()
        overlaps.read()
        val failure = IllegalStateException("invalid overlap.ignore")
        result = { Result.failure(failure) }

        overlaps.read()

        assertEquals(OverlapState.Failed(failure), overlaps.state)
        assertEquals(emptyList(), overlaps.sharedOf(overlapTask1.path))
    }

    @Test
    fun `worktrees that weren't compared are kept with their reason`() = runTest {
        val skipped = listOf(SkippedWorktree(overlapTask3.path, overlapTask3.branch, OverlapSkipReason.NO_BASE))
        result = { Result.success(WorktreeOverlap(emptyList(), skipped)) }
        val overlaps = overlaps()

        overlaps.read()

        assertEquals(OverlapState.Read(emptyMap(), skipped), overlaps.state)
    }
}

package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.DiagnosticKind
import dev.taxilane.domain.model.HerdrAppCheckout
import dev.taxilane.domain.usecase.BranchDeletion
import dev.taxilane.domain.usecase.HerdrAppBranchOutcome
import dev.taxilane.domain.usecase.HerdrAppSync
import dev.taxilane.domain.usecase.HerdrAppSyncFailure
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.IOException
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class HerdrAppWorktreeWatchTest {

    private val now = Instant.parse("2026-12-10T12:00:00Z")
    private val logged = mutableListOf<DiagnosticEntry>()
    private val checkout = HerdrAppCheckout("/home/dev/.herdr/worktrees/main-repo/feature-login", "feature/login", "/home/dev/projects/main-repo")

    private fun watch(result: () -> Result<HerdrAppSync>) = HerdrAppWorktreeWatch({ result() }, { logged += it }) { now }

    @Test
    fun `a provisioned or deleted change refreshes the lists and logs nothing`() = runTest {
        var refreshed = 0

        watch { Result.success(HerdrAppSync(provisioned = listOf(checkout.path))) }.check { refreshed++ }
        watch { Result.success(HerdrAppSync(branches = listOf(HerdrAppBranchOutcome(checkout, BranchDeletion.Deleted)))) }.check { refreshed++ }
        watch { Result.success(HerdrAppSync()) }.check { refreshed++ }

        assertEquals(2, refreshed)
        assertTrue(logged.isEmpty())
    }

    @Test
    fun `kept branches and failures go to the diagnostics log`() = runTest {
        val result = HerdrAppSync(
            branches = listOf(
                HerdrAppBranchOutcome(checkout, BranchDeletion.KeptNotMerged),
                HerdrAppBranchOutcome(checkout.copy(branch = "fix/crash"), BranchDeletion.KeptFailed("locked")),
            ),
            failures = listOf(HerdrAppSyncFailure(checkout.path, IOException("disk full"))),
        )

        watch { Result.success(result) }.check { }

        assertEquals(
            listOf(
                "couldn't handle the Herdr app's worktree ${checkout.path}: disk full",
                "kept branch feature/login of the Herdr app's removed worktree ${checkout.path} because it isn't merged into the main branch",
                "kept branch fix/crash of the Herdr app's removed worktree ${checkout.path} because locked",
            ),
            logged.map { it.message },
        )
        assertTrue(logged.all { it.kind == DiagnosticKind.BACKGROUND_TASK && it.timestamp == now })
        assertTrue(logged[0].stackTrace.orEmpty().isNotEmpty())
    }

    @Test
    fun `a failed check is logged`() = runTest {
        watch { Result.failure(IOException("unreadable")) }.check { }

        assertEquals(listOf("couldn't check the Herdr app's worktrees: unreadable"), logged.map { it.message })
    }

    @Test
    fun `the same failure is logged once until it changes or clears`() = runTest {
        var result: Result<HerdrAppSync> = Result.failure(IOException("unreadable"))
        val watch = watch { result }

        watch.check { }
        watch.check { }
        result = Result.success(HerdrAppSync())
        watch.check { }
        result = Result.failure(IOException("unreadable"))
        watch.check { }

        assertEquals(2, logged.size)
    }

    @Test
    fun `the watch checks again after each interval`() = runTest {
        var checks = 0
        val job = launch { watch { checks++; Result.success(HerdrAppSync()) }.run({ 15.seconds }) { } }

        runCurrent()
        advanceTimeBy(31.seconds)
        job.cancel()

        assertEquals(3, checks)
    }
}

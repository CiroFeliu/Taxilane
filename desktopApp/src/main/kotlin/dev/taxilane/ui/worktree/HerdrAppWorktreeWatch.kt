package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.DiagnosticKind
import dev.taxilane.domain.usecase.BranchDeletion
import dev.taxilane.domain.usecase.HerdrAppBranchOutcome
import dev.taxilane.domain.usecase.HerdrAppSync
import kotlinx.coroutines.delay
import java.time.Instant
import kotlin.time.Duration

class HerdrAppWorktreeWatch(
    private val sync: suspend () -> Result<HerdrAppSync>,
    private val record: (DiagnosticEntry) -> Unit,
    private val now: () -> Instant,
) {
    suspend fun run(interval: suspend () -> Duration, onChanged: () -> Unit) {
        while (true) {
            check(onChanged)
            delay(interval())
        }
    }

    private var lastEntries = emptySet<String>()

    suspend fun check(onChanged: () -> Unit) {
        val entries = sync().fold(
            onSuccess = { result ->
                if (result.changed) onChanged()
                result.failures.map { "couldn't handle the Herdr app's worktree ${it.path}: ${it.error.message}" to it.error } +
                    result.branches.mapNotNull(::keptMessage).map { it to null }
            },
            onFailure = { listOf("couldn't check the Herdr app's worktrees: ${it.message}" to it) },
        )
        entries.filter { (message, _) -> message !in lastEntries }.forEach { (message, error) -> log(message, error) }
        lastEntries = entries.map { it.first }.toSet()
    }

    private fun keptMessage(outcome: HerdrAppBranchOutcome): String? {
        val reason = when (val deletion = outcome.deletion) {
            BranchDeletion.Deleted -> return null
            BranchDeletion.KeptNotMerged -> "it isn't merged into the main branch"
            is BranchDeletion.KeptFailed -> deletion.reason
        }
        return "kept branch ${outcome.checkout.branch} of the Herdr app's removed worktree ${outcome.checkout.path} because $reason"
    }

    private fun log(message: String, error: Throwable?) {
        record(DiagnosticEntry(now(), DiagnosticKind.BACKGROUND_TASK, message, error?.stackTraceToString()))
    }
}

package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.ProvisioningRecordStore
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

internal suspend fun <T> settlingProvisioningMark(
    records: ProvisioningRecordStore,
    worktreePath: String,
    steps: suspend () -> T,
): T {
    if (records.isProvisioned(worktreePath)) return steps()
    return try {
        runSuspendCatching { steps().also { finish(records, worktreePath) } }
            .onFailure { settleAfter(it, records, worktreePath) }
            .getOrThrow()
    } catch (cancelled: CancellationException) {
        settleAfter(cancelled, records, worktreePath)
        throw cancelled
    }
}

private fun finish(records: ProvisioningRecordStore, worktreePath: String) {
    try {
        records.markProvisioned(worktreePath)
    } catch (error: IOException) {
        throw WorktreeError.SecretCopyFailed(error)
    }
}

private fun settleAfter(cause: Throwable, records: ProvisioningRecordStore, worktreePath: String) {
    try {
        if (cause is WorktreeError.PostCreateCommandFailed) records.markProvisioned(worktreePath) else records.clearProvisioned(worktreePath)
    } catch (error: IOException) {
        cause.addSuppressed(error)
    }
}

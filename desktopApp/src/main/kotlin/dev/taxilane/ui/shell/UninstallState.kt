package dev.taxilane.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.usecase.UninstallItem
import dev.taxilane.domain.usecase.UninstallOutcome
import dev.taxilane.domain.usecase.UninstallPreview
import dev.taxilane.domain.model.runSuspendCatching

class UninstallActions(
    val preview: suspend () -> UninstallPreview,
    val apply: suspend (List<UninstallItem>) -> List<UninstallOutcome>,
    val releaseLock: () -> Unit,
    val acquireLock: () -> Unit,
    val exit: () -> Unit,
)

class UninstallState(private val actions: UninstallActions) {
    var pending by mutableStateOf<UninstallPreview?>(null)
        private set
    var failures by mutableStateOf<List<UninstallOutcome>>(emptyList())
        private set
    var working by mutableStateOf(false)
        private set
    var previewError by mutableStateOf<Throwable?>(null)
        private set

    suspend fun request() {
        failures = emptyList()
        previewError = null
        runSuspendCatching { actions.preview() }
            .onSuccess { pending = it }
            .onFailure { previewError = it }
    }

    fun cancel() {
        if (!working) pending = null
    }

    suspend fun confirm() {
        val preview = pending ?: return
        working = true
        actions.releaseLock()
        var exiting = false
        try {
            val outcomes = actions.apply(preview.items)
            exiting = outcomes.all { it.removed }
            if (exiting) return actions.exit()
            pending = null
            failures = outcomes.filterNot { it.removed }
        } finally {
            if (!exiting) {
                actions.acquireLock()
                working = false
            }
        }
    }

    fun dismissPreviewError() {
        previewError = null
    }

    fun dismissFailures() {
        failures = emptyList()
    }
}

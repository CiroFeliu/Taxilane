package dev.taxilane.ui.machine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.model.BuildTurnState
import dev.taxilane.domain.model.slotsInUse

class BuildTurnWatch(private val read: suspend () -> Result<BuildTurnState>) {
    var state by mutableStateOf<BuildTurnState?>(null)
        private set
    var failure by mutableStateOf<Throwable?>(null)
        private set

    val isActive: Boolean
        get() = state?.let { it.running.isNotEmpty() || it.waiting.isNotEmpty() } ?: false

    val summary: MachineSummary?
        get() = state?.let {
            MachineSummary(it.waiting.size, poolInUse = it.running.size, poolLimit = it.limit, slotsInUse = it.running.slotsInUse)
        }

    suspend fun refresh() {
        read().fold({ state = it; failure = null }, { failure = it })
    }

    fun dismissFailure() {
        failure = null
    }
}

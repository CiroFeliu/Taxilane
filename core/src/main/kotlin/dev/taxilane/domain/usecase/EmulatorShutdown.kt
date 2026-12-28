package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.AndroidSdk
import dev.taxilane.domain.model.AvdFailure
import dev.taxilane.domain.model.AvdProblem
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.delay

sealed interface EmulatorExit {
    data object NotRunning : EmulatorExit
    data object Stopped : EmulatorExit
    data class Failed(val error: WorktreeError) : EmulatorExit
}

class EmulatorShutdown(
    private val sdk: AndroidSdk,
    private val pause: suspend (Long) -> Unit = { delay(it) },
    private val pollIntervalMs: Long = POLL_INTERVAL_MS,
    private val exitTimeoutMs: Long = EXIT_TIMEOUT_MS,
) {

    suspend operator fun invoke(config: ProjectConfig, serial: String): EmulatorExit =
        runSuspendCatching { stopAndWait(config, serial) }.getOrElse { error ->
            EmulatorExit.Failed(error as? WorktreeError ?: AvdFailure(AvdProblem.EmulatorNotStopped(serial, error.toString())))
        }

    private suspend fun stopAndWait(config: ProjectConfig, serial: String): EmulatorExit {
        val location = sdk.locate(config.baseRepositoryPath)
        if (serial !in sdk.deviceStates(location, setOf(serial))) return EmulatorExit.NotRunning
        sdk.stopEmulator(location, serial)
        var waited = 0L
        while (serial in sdk.deviceStates(location, setOf(serial))) {
            if (waited >= exitTimeoutMs) throw WorktreeError.EmulatorDidNotExit(serial, serial.removePrefix("emulator-").toInt())
            pause(pollIntervalMs)
            waited += pollIntervalMs
        }
        return EmulatorExit.Stopped
    }

    companion object {
        const val POLL_INTERVAL_MS = 1_000L
        const val EXIT_TIMEOUT_MS = 30_000L
    }
}

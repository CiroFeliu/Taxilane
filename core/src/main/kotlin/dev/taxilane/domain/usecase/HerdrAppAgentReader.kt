package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.model.HerdrAppTerminal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

class HerdrAppAgentReader(
    private val app: HerdrAppClient,
    private val now: () -> Long = System::currentTimeMillis,
) {
    @Volatile
    private var retryAt = 0L

    suspend fun read(): List<HerdrAppTerminal> {
        if (now() < retryAt || !app.isInstalled()) return emptyList()
        return try {
            withTimeout(READ_TIMEOUT_MILLIS) {
                if (app.coreRunning()) app.terminals().filter { it.shownInApp && it.hasLiveAgent } else emptyList()
            }
        } catch (error: CancellationException) {
            if (error is TimeoutCancellationException) failed() else throw error
        } catch (error: Exception) {
            failed()
        }
    }

    private fun failed(): List<HerdrAppTerminal> {
        retryAt = now() + BACK_OFF_MILLIS
        return emptyList()
    }

    private companion object {
        const val READ_TIMEOUT_MILLIS = 5_000L
        const val BACK_OFF_MILLIS = 30_000L
    }
}

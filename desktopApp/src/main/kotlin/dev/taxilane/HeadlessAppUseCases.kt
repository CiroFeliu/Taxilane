package dev.taxilane

import dev.taxilane.domain.model.HeadlessAppProcess
import dev.taxilane.domain.model.HeadlessAppStop

data class HeadlessAppUseCases(
    val declared: suspend () -> Boolean,
    val read: suspend (String) -> Result<HeadlessAppProcess?>,
    val stop: suspend (String) -> Result<HeadlessAppStop>,
) {
    companion object {
        val NONE = HeadlessAppUseCases(
            declared = { false },
            read = { Result.success(null) },
            stop = { Result.success(HeadlessAppStop(wasRunning = false, pid = null)) },
        )
    }
}

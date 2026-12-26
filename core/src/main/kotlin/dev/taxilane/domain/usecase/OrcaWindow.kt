package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.model.runSuspendCatching

internal suspend fun OrcaClient.raiseWindow(): Unit = runSuspendCatching { bringToFront() }.getOrDefault(Unit)

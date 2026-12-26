package dev.taxilane.engine

import dev.taxilane.domain.io.EnginePorts
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.usecase.WorktreeEnvironmentCache
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant

fun fakeEngineOptions(
    clock: () -> Instant = Instant::now,
    pauseWhileWaiting: suspend (Duration) -> Unit = { delay(it.toMillis()) },
    pauseWhileStartingApp: suspend (Long) -> Unit = { delay(it) },
    environmentCache: WorktreeEnvironmentCache? = null,
    reportDiagnostic: (DiagnosticEntry) -> Unit = {},
): EngineOptions = EngineOptions(reportDiagnostic, clock, pauseWhileWaiting, pauseWhileStartingApp, environmentCache)

fun fakeEngine(ports: EnginePorts): TaxilaneEngine = TaxilaneEngine(ports, fakeEngineOptions())

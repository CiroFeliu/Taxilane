package dev.taxilane

import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.io.HerdrAppConfigSource
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.usecase.HerdrAppFolder
import dev.taxilane.engine.TaxilaneEngine
import dev.taxilane.ui.worktree.HerdrAppWorktreeWatch
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant

internal suspend fun herdrAppFolder(
    config: HerdrAppConfigSource,
    app: HerdrAppClient,
    runnerInUse: RunnerId?,
    io: CoroutineDispatcher = Dispatchers.IO,
): HerdrAppFolder? =
    withContext(io) {
        runCatching { config.worktreesRoot()?.takeIf { app.isInstalled() } }.getOrNull()?.let { HerdrAppFolder(it, inUse = runnerInUse == RunnerId.HERDR_APP) }
    }

internal fun herdrAppWorktreeWatch(engine: TaxilaneEngine, log: DiagnosticsLog, io: CoroutineDispatcher = Dispatchers.IO) = HerdrAppWorktreeWatch(
    sync = { withContext(io) { engine.syncHerdrAppWorktrees() } },
    record = log::record,
    now = Instant::now,
)

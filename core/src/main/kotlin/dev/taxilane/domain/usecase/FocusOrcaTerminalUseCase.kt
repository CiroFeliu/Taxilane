package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.model.OrcaPane
import dev.taxilane.domain.model.OrcaTerminalNotFound
import dev.taxilane.domain.model.runSuspendCatching

class FocusOrcaTerminalUseCase(private val orca: OrcaClient) {

    suspend operator fun invoke(pane: OrcaPane): Result<Unit> = runSuspendCatching {
        val terminal = orca.terminals(pane.workspace).firstOrNull { it.paneKey == pane.key } ?: throw OrcaTerminalNotFound()
        orca.switchTo(terminal.handle)
        orca.raiseWindow()
    }
}

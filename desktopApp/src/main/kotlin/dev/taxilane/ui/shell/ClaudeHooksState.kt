package dev.taxilane.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.usecase.ClaudeCodeHooks
import dev.taxilane.domain.usecase.CommandLineTool
import dev.taxilane.domain.usecase.CommandLineToolInstallation
import dev.taxilane.domain.usecase.CommandLineToolStatus
import dev.taxilane.domain.model.CommandLineToolState
import dev.taxilane.domain.model.HooksInstallState
import dev.taxilane.domain.model.UserFile
import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.usecase.HooksPreview
import dev.taxilane.domain.usecase.HooksStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HooksAction { INSTALL, UPDATE, REMOVE }

data class PendingHooksChange(val action: HooksAction, val path: String, val preview: HooksPreview)

class ClaudeHooksState(
    private val hooks: ClaudeCodeHooks,
    private val settingsPath: () -> String,
    private val tool: CommandLineTool,
    val installNotice: NoticeDismissal,
    val repairNotice: NoticeDismissal,
) {
    var status by mutableStateOf<HooksStatus?>(null)
        private set
    var pending by mutableStateOf<PendingHooksChange?>(null)
        private set
    var error by mutableStateOf<Throwable?>(null)
        private set
    var toolStatus by mutableStateOf<CommandLineToolStatus?>(null)
        private set
    var toolInstallation by mutableStateOf<CommandLineToolInstallation?>(null)
        private set
    var toolError by mutableStateOf<Throwable?>(null)
        private set
    var toolReadError by mutableStateOf<Throwable?>(null)
        private set

    val installAction: HooksAction? get() = when (status?.state) {
        HooksInstallState.MISSING -> HooksAction.INSTALL
        HooksInstallState.OUTDATED -> HooksAction.UPDATE
        else -> null
    }

    val toolReady: Boolean get() = toolStatus?.usableByHooks == true

    val toolNeedsAttention: Boolean get() = toolStatus?.usableByHooks == false

    val offersToolInstallation: Boolean
        get() = toolStatus?.canInstall == true && (toolNeedsRepair || toolStatus?.state == CommandLineToolState.MISSING)

    val canChangeHooks: Boolean get() = toolReady

    val canRemove: Boolean get() = status?.state.let { it == HooksInstallState.INSTALLED || it == HooksInstallState.OUTDATED }

    val suggestsInstalling: Boolean
        get() = !installNotice.dismissed && toolStatus != null && installAction != null

    val suggestsRepairing: Boolean
        get() = !repairNotice.dismissed && canRemove && toolNeedsRepair && toolNeedsAttention

    val toolNeedsRepair: Boolean get() = toolStatus?.state?.needsRepair == true

    suspend fun refresh() = coroutineScope {
        launch { refreshHooks() }
        launch { refreshTool() }
        Unit
    }

    private suspend fun refreshHooks() {
        val path = settingsPath()
        val read = withContext(Dispatchers.IO) { hooks.status(path) }
        status = read.getOrNull()
        error = read.exceptionOrNull()
    }

    suspend fun refreshTool() {
        toolReadError = null
        runSuspendCatching {
            toolStatus = withContext(Dispatchers.IO) { tool.status() }
            if (!toolNeedsRepair) repairNotice.forget()
        }.onFailure { toolReadError = it }
    }

    suspend fun installTool() {
        val result = withContext(Dispatchers.IO) { tool.install() }
        toolInstallation = result.getOrNull()
        toolError = result.exceptionOrNull()
        refreshTool()
    }

    suspend fun removeTool() {
        val result = withContext(Dispatchers.IO) { tool.remove() }
        toolInstallation = null
        toolError = result.exceptionOrNull()
        refreshTool()
    }

    fun dismissToolError() {
        toolError = null
    }

    fun request(action: HooksAction) {
        if (action != HooksAction.REMOVE && !canChangeHooks) return
        val path = settingsPath()
        val preview = if (action == HooksAction.REMOVE) hooks.previewUninstall(UserFile(path)) else hooks.previewInstall(UserFile(path))
        preview.onSuccess {
            error = null
            pending = PendingHooksChange(action, path, it)
        }.onFailure { error = it }
    }

    fun cancel() {
        pending = null
    }

    fun confirm() {
        val change = pending ?: return
        pending = null
        val result = if (change.action == HooksAction.REMOVE) hooks.uninstall(UserFile(change.path)) else hooks.install(UserFile(change.path))
        result.onFailure { error = it }
        status = hooks.status(change.path).getOrNull() ?: status
    }

    fun dismissError() {
        error = null
    }
}

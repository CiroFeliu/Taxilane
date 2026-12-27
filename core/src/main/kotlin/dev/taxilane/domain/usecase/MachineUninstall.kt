package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.KmpTestWiring
import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.UserFile
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching

enum class UninstallItemKind(val id: String) {
    CLAUDE_HOOKS("claude-hooks"),
    CODEX_GUIDE("codex-guide"),
    GEMINI_GUIDE("gemini-guide"),
    GRADLE_INIT_SCRIPT("gradle-init-script"),
    COMMAND_LINE_TOOL("command-line-tool"),
    TAXILANE_FOLDER("taxilane-folder"),
}

data class UninstallItem(val kind: UninstallItemKind, val path: String, val problem: WorktreeError? = null)

data class UninstallPreview(val items: List<UninstallItem>, val herdrRemoval: List<String>? = null) {
    val isEmpty: Boolean get() = items.isEmpty()
}

data class UninstallOutcome(val item: UninstallItem, val error: String? = null) {
    val removed: Boolean get() = error == null
}

data class MachineUninstallPaths(
    val claudeSettings: String,
    val codexInstructions: String,
    val geminiInstructions: String,
    val taxilaneFolder: String,
)

class MachineUninstall(
    private val fileManager: FileManager,
    private val kmpTestWiring: KmpTestWiring,
    private val commandLineTool: CommandLineTool,
    private val paths: MachineUninstallPaths,
    private val herdrPluginHealth: HerdrPluginHealth? = null,
    private val installChannel: (suspend () -> InstallChannel)? = null,
) {
    private val hooks = ClaudeCodeHooks(fileManager)
    private val instructions = AgentInstructionsBlock(fileManager)

    suspend fun preview(): UninstallPreview {
        val items = listOfNotNull(
            item(UninstallItemKind.CLAUDE_HOOKS, paths.claudeSettings) { hasHooks() }?.withProblemOf(hooks.previewUninstall(UserFile(paths.claudeSettings))),
            guide(UninstallItemKind.CODEX_GUIDE, paths.codexInstructions),
            guide(UninstallItemKind.GEMINI_GUIDE, paths.geminiInstructions),
            item(UninstallItemKind.GRADLE_INIT_SCRIPT, kmpTestWiring.initScriptPath()) { kmpTestWiring.hasInitScript() },
            launcher(),
            item(UninstallItemKind.TAXILANE_FOLDER, paths.taxilaneFolder) { fileManager.exists(it) },
        )
        return UninstallPreview(items, herdrRemoval())
    }

    suspend fun apply(items: List<UninstallItem>): List<UninstallOutcome> = items.map { item ->
        runSuspendCatching { remove(item) }.fold(
            onSuccess = { UninstallOutcome(item) },
            onFailure = { UninstallOutcome(item, it.message ?: it::class.simpleName) },
        )
    }

    private suspend fun remove(item: UninstallItem) {
        when (item.kind) {
            UninstallItemKind.CLAUDE_HOOKS -> hooks.uninstall(UserFile(item.path)).getOrThrow()
            UninstallItemKind.CODEX_GUIDE, UninstallItemKind.GEMINI_GUIDE -> instructions.uninstall(UserFile(item.path)).getOrThrow()
            UninstallItemKind.GRADLE_INIT_SCRIPT -> kmpTestWiring.uninstallInitScript()
            UninstallItemKind.COMMAND_LINE_TOOL -> commandLineTool.remove().getOrThrow()
            UninstallItemKind.TAXILANE_FOLDER -> fileManager.deleteRecursively(item.path)
        }
    }

    private inline fun item(kind: UninstallItemKind, path: String, present: (String) -> Boolean): UninstallItem? =
        UninstallItem(kind, path).takeIf { present(path) }

    private fun guide(kind: UninstallItemKind, path: String): UninstallItem? =
        item(kind, path) { instructions.status(it).hasBlock }?.withProblemOf(instructions.prepareChange(UserFile(path)))

    private fun UninstallItem.withProblemOf(change: Result<*>): UninstallItem = copy(problem = change.exceptionOrNull() as? WorktreeError)

    private fun hasHooks(): Boolean {
        val text = runSuspendCatching { fileManager.readText(paths.claudeSettings) }.getOrNull() ?: return false
        return hooks.previewUninstall(UserFile(paths.claudeSettings)).fold(
            onSuccess = { !it.isEmpty },
            onFailure = { mentionsHooks(text) },
        )
    }

    private fun mentionsHooks(text: String): Boolean =
        text.contains(ClaudeCodeHooks.TAXILANE_PREFIX) || text.contains(LegacyNames.HOOK_PREFIX)

    private suspend fun launcher(): UninstallItem? {
        if (installChannel?.invoke() == InstallChannel.HOMEBREW) return null
        val status = commandLineTool.status()
        val launcher = status.launcher?.takeIf { status.installedByApp } ?: return null
        return UninstallItem(UninstallItemKind.COMMAND_LINE_TOOL, launcher)
    }

    private suspend fun herdrRemoval(): List<String>? {
        val health = herdrPluginHealth ?: return null
        return health.removalStep(health.status())?.let { listOf("herdr") + it.arguments }
    }
}

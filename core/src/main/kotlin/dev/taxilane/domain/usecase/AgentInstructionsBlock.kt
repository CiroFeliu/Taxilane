package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.AgentFile
import dev.taxilane.domain.model.RepositoryFile
import dev.taxilane.domain.model.UserFile
import dev.taxilane.domain.model.joinPath

enum class GuideBlockState { INSTALLED, OUTDATED, MISSING }

data class GuideBlockStatus(val path: String, val state: GuideBlockState, val duplicatesOutside: Boolean) {
    val hasBlock: Boolean get() = state != GuideBlockState.MISSING
}

class AgentInstructionsBlock(private val fileManager: FileManager) {

    private val editor = AgentFileEditor(fileManager)

    fun fileAt(path: String): AgentFile {
        val holders = listOfNotNull(workingTreeOf(realFoldersAbove(path)), workingTreeOf(foldersAbove(path))).map { RepositoryFile(path, it) }
        return holders.firstOrNull { !editor.staysInside(it) } ?: holders.firstOrNull() ?: UserFile(path)
    }

    private fun workingTreeOf(folders: Sequence<String>): String? = folders.firstOrNull { fileManager.exists(joinPath(it, GIT_ENTRY)) }

    private fun realFoldersAbove(path: String): Sequence<String> =
        foldersAbove(path).mapNotNull(fileManager::realPath).take(1).map { folderPath(it.replace('\\', '/')) }.flatMap { sequenceOf(it) + foldersAbove(it) }

    fun prepareChange(file: AgentFile): Result<String?> = runCatching {
        editor.check(file)
        editor.linkTarget(file)
    }

    fun status(path: String): GuideBlockStatus {
        val text = fileManager.readText(path).orEmpty()
        val match = BLOCK.find(text)
        val state = when {
            match == null -> GuideBlockState.MISSING
            match.value == current() -> GuideBlockState.INSTALLED
            else -> GuideBlockState.OUTDATED
        }
        val outside = if (match == null) text else text.removeRange(match.range)
        return GuideBlockStatus(path, state, DUPLICATED_WORKFLOW.containsMatchIn(outside))
    }

    fun install(file: AgentFile): Result<GuideBlockStatus> = runCatching {
        val text = fileManager.readText(file.path).orEmpty()
        val match = BLOCK.find(text)
        val updated = when {
            match != null -> text.replaceRange(match.range, current())
            text.isEmpty() -> current() + "\n"
            else -> text + (if (text.endsWith("\n")) "\n" else "\n\n") + current() + "\n"
        }
        if (updated != text) editor.write(file, updated)
        status(file.path)
    }

    fun uninstall(file: AgentFile): Result<GuideBlockStatus> = runCatching {
        val text = fileManager.readText(file.path).orEmpty()
        val match = BLOCK.find(text) ?: return@runCatching status(file.path)
        val end = if (text.startsWith("\n", match.range.last + 1)) match.range.last + 2 else match.range.last + 1
        val preceding = text.substring(0, match.range.first)
        val before = if (preceding.endsWith("\n\n")) preceding.dropLast(1) else preceding
        editor.write(file, before + text.substring(end))
        status(file.path)
    }

    companion object {
        const val VERSION = 1

        private const val OPEN = "<!-- taxilane:guide v$VERSION -->"
        private const val CLOSE = "<!-- /taxilane:guide -->"
        private const val BODY = "Taxilane's workflow rules for agents (worktrees, parallel sessions, shared resources, cleanup): run `taxilane guide`."

        private val BLOCK = Regex("<!-- (?:taxilane|shogun):guide v\\d+ -->.*?<!-- /(?:taxilane|shogun):guide -->", RegexOption.DOT_MATCHES_ALL)
        private val DUPLICATED_WORKFLOW = Regex("(?:taxilane|shogun) (new|open|clean)\\b")

        fun current(): String = "$OPEN\n$BODY\n$CLOSE"
    }
}

package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.insideFolder
import dev.taxilane.domain.model.runSuspendCatching
import kotlin.coroutines.cancellation.CancellationException

data class HerdrAppHolders(val spaces: List<String>, val terminals: List<String>)

class CloseHerdrAppSpacesUseCase(
    private val app: HerdrAppClient,
    private val recordRemoval: (String) -> Unit,
    private val onUnrecorded: (String, Throwable) -> Unit,
    private val inside: (String, String) -> Boolean = ::insideFolder,
) {
    fun beforeRemoving(path: String) {
        runSuspendCatching { recordRemoval(path) }.onFailure { onUnrecorded(path, it) }
    }

    suspend fun holders(paths: Collection<String>): Map<String, HerdrAppHolders> {
        if (paths.isEmpty() || !app.isInstalled()) return emptyMap()
        return quietly(emptyMap()) {
            if (!app.coreRunning()) return@quietly emptyMap()
            val terminals = app.terminals().filter { it.shownInApp }
            val spaces = if (app.windowRunning()) app.spaces() else emptyList()
            paths.associateWith { path ->
                val (within, outside) = terminals.partition { inside(it.folder, path) }
                val inPath = within.map { it.address }
                val elsewhere = outside.map { it.address }.toSet()
                val owned = spaces.filter { space ->
                    val folderInside = space.folder?.let { inside(it, path) } == true
                    (folderInside && space.terminals.none { it in elsewhere }) || (space.terminals.isNotEmpty() && space.terminals.all { it in inPath })
                }
                val covered = owned.flatMap { it.terminals }.toSet()
                HerdrAppHolders(owned.map { it.id }, inPath.filter { it !in covered })
            }.filterValues { it.spaces.isNotEmpty() || it.terminals.isNotEmpty() }
        }
    }

    suspend fun close(holders: Map<String, HerdrAppHolders>, removedPaths: Collection<String>): List<CleanupFailure> =
        removedPaths.mapNotNull { path -> holders[path]?.let { closeOne(it) }?.let { CleanupFailure(path, it) } }

    suspend fun closeOne(holders: HerdrAppHolders): WorktreeError? {
        val failures = holders.spaces.mapNotNull { space -> failureOf { app.closeSpace(space) } } +
            holders.terminals.mapNotNull { terminal -> failureOf { app.killTerminal(terminal) } }
        return failures.firstOrNull()
    }

    private suspend fun failureOf(action: suspend () -> Unit): WorktreeError? = try {
        action()
        null
    } catch (error: CancellationException) {
        throw error
    } catch (error: WorktreeError) {
        error
    } catch (error: Exception) {
        HerdrAppError.CommandFailed(emptyList(), error.message.orEmpty())
    }

    private suspend fun <T> quietly(fallback: T, read: suspend () -> T): T = try {
        read()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        fallback
    }
}

fun WorktreeError.herdrAppDetail(): String = if (this is HerdrAppError.CommandFailed) detail else message

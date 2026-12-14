package dev.taxilane.ui.worktree

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.HerdrAppUseCases
import dev.taxilane.domain.usecase.CleanupFailure
import dev.taxilane.domain.usecase.HerdrAppFolder
import dev.taxilane.ui.actions.OpenTarget
import dev.taxilane.ui.i18n.Strings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class RunnerOpenings(
    private val scope: CoroutineScope,
    private val onOpened: (String, WorktreeSuccess) -> Unit,
    private val onFailed: (String, Throwable) -> Unit,
) {
    var opening by mutableStateOf<Map<OpenTarget, Set<String>>>(emptyMap())
        private set

    fun of(target: OpenTarget): Set<String> = opening[target].orEmpty()

    fun open(target: OpenTarget, path: String, run: suspend () -> Result<WorktreeSuccess>) {
        mark(target, path, true)
        scope.launch {
            try {
                run().onSuccess { onOpened(path, it) }.onFailure { onFailed(path, it) }
            } finally {
                mark(target, path, false)
            }
        }
    }

    private fun mark(target: OpenTarget, path: String, busy: Boolean) {
        val paths = of(target).let { if (busy) it + path else it - path }
        opening = opening + (target to paths)
    }
}

class HerdrAppRemovals(private val scope: CoroutineScope, private val useCases: HerdrAppUseCases) {
    var holderPaths by mutableStateOf<Set<String>>(emptySet())
        private set
    var folder by mutableStateOf<HerdrAppFolder?>(null)
        private set

    fun readFolder() {
        scope.launch { folder = useCases.folder() }
    }
    var closeFailures by mutableStateOf<List<CleanupFailure>>(emptyList())
        private set

    private var lookup: Job? = null

    fun lookUp(paths: List<String>) {
        holderPaths = emptySet()
        lookup?.cancel()
        lookup = scope.launch { holderPaths = useCases.withHolders(paths) }
    }

    fun failed(failures: List<CleanupFailure>) {
        closeFailures = failures
    }

    fun dismissCloseFailures() {
        closeFailures = emptyList()
    }
}

val ProjectWorktrees.pendingRemovalOpenInHerdr: Boolean
    get() = worktreePendingRemoval?.path in openInHerdrPaths

val ProjectWorktrees.pendingRemovalHasOrcaTerminals: Boolean
    get() = worktreePendingRemoval?.path in orcaTerminalPaths

fun ProjectWorktrees.removalRunnerNotices(strings: Strings): List<String> = listOfNotNull(
    strings.herdrWorkspaceWillClose.takeIf { pendingRemovalOpenInHerdr },
    strings.orcaTerminalsWillClose.takeIf { pendingRemovalHasOrcaTerminals },
    strings.herdrAppSpaceWillClose.takeIf { worktreePendingRemoval?.path in herdrApp.holderPaths },
)

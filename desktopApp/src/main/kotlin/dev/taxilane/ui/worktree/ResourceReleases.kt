package dev.taxilane.ui.worktree

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.ReleaseResourcesUseCases
import dev.taxilane.domain.usecase.WorktreeResourcePlan
import dev.taxilane.ui.i18n.Strings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

data class ResourceReleaseFailure(val path: String, val detail: String)

class ResourceReleases(private val scope: CoroutineScope, private val useCases: ReleaseResourcesUseCases) {
    var failures by mutableStateOf<List<ResourceReleaseFailure>>(emptyList())
        private set

    fun release(path: String, plan: WorktreeResourcePlan) {
        scope.launch {
            val released = useCases.release(plan)
            failures = failures + released.failures.map { ResourceReleaseFailure(path, it) }
        }
    }

    fun dismiss() {
        failures = emptyList()
    }
}

fun resourceReleaseLines(failures: List<ResourceReleaseFailure>, strings: Strings): List<String> =
    failures.groupBy { it.path }.map { (path, failed) -> strings.resourceReleaseFailed(path, failed.joinToString("; ") { it.detail }) }

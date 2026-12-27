package dev.taxilane.ui.worktree

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class CleanupOptions(
    val deleteBranches: Boolean = false,
    val stopGradleDaemons: Boolean = true,
    val stopMavenDaemons: Boolean = true,
    val stopEmulators: Boolean = true,
    val deleteOrphanedAvds: Boolean = true,
    val deleteSimulators: Boolean = true,
    val deleteDerivedData: Boolean = true,
    val downComposeProjects: Boolean = true,
    val removeComposeVolumes: Boolean = false,
)

class CleanupChoices {
    var deleteBranches by mutableStateOf(false)
    var stopGradleDaemons by mutableStateOf(true)
    var stopMavenDaemons by mutableStateOf(true)
    var stopEmulators by mutableStateOf(true)
    var deleteOrphanedAvds by mutableStateOf(true)
    var deleteSimulators by mutableStateOf(true)
    var deleteDerivedData by mutableStateOf(true)
    private var takesDownCompose by mutableStateOf(true)
    var downComposeProjects: Boolean
        get() = takesDownCompose
        set(value) {
            takesDownCompose = value
            if (!value) removeComposeVolumes = false
        }
    var removeComposeVolumes by mutableStateOf(false)

    fun toOptions() = CleanupOptions(
        deleteBranches = deleteBranches,
        stopGradleDaemons = stopGradleDaemons,
        stopMavenDaemons = stopMavenDaemons,
        stopEmulators = stopEmulators,
        deleteOrphanedAvds = deleteOrphanedAvds,
        deleteSimulators = deleteSimulators,
        deleteDerivedData = deleteDerivedData,
        downComposeProjects = downComposeProjects,
        removeComposeVolumes = removeComposeVolumes,
    )
}

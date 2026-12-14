package dev.taxilane.ui.worktree

data class CleanupOptions(
    val deleteBranches: Boolean = false,
    val stopGradleDaemons: Boolean = true,
    val stopMavenDaemons: Boolean = true,
    val stopEmulators: Boolean = true,
    val deleteSimulators: Boolean = true,
    val deleteDerivedData: Boolean = true,
    val downComposeProjects: Boolean = true,
    val removeComposeVolumes: Boolean = false,
)

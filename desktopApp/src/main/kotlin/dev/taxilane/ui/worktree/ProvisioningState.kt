package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.ProvisionDrift

sealed interface ProvisioningState {
    data object Checking : ProvisioningState
    data object Unavailable : ProvisioningState
    data class Checked(val drift: List<ProvisionDrift>) : ProvisioningState
}

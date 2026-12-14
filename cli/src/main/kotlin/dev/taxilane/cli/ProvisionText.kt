package dev.taxilane.cli

import dev.taxilane.domain.model.ProvisionDriftState
import dev.taxilane.domain.model.ProvisionMode
import dev.taxilane.domain.model.ProvisionedFile

internal fun driftLabel(state: ProvisionDriftState): String = when (state) {
    ProvisionDriftState.MISSING -> "missing"
    ProvisionDriftState.DIFFERS -> "differs"
    ProvisionDriftState.NOT_LINKED -> "not linked"
    ProvisionDriftState.DELETED_IN_BASE -> "deleted in base"
}

internal fun provisionedLabel(file: ProvisionedFile): String = when (file.mode) {
    ProvisionMode.COPIED -> file.path
    ProvisionMode.LINKED -> "${file.path} (linked)"
    ProvisionMode.COPIED_INSTEAD_OF_LINKING -> "${file.path} (copied: symbolic links aren't available)"
}

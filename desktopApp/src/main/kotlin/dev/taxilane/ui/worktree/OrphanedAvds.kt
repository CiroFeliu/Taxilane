package dev.taxilane.ui.worktree

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.EmulatorUseCases
import dev.taxilane.domain.model.OwnedAvd
import dev.taxilane.domain.usecase.AvdDeletion

class OrphanedAvds(private val emulator: EmulatorUseCases) {

    var found by mutableStateOf<List<OwnedAvd>>(emptyList())
        private set

    suspend fun refresh(declared: Boolean, isCurrent: () -> Boolean) {
        if (!declared) {
            found = emptyList()
            return
        }
        val orphans = emulator.orphans().getOrNull() ?: return
        if (isCurrent()) found = orphans
    }

    suspend fun delete(listed: List<OwnedAvd>, handled: Set<String>): AvdDeletion =
        if (listed.isEmpty()) AvdDeletion() else emulator.deleteOrphans { it in listed && it.worktreePath !in handled }
}

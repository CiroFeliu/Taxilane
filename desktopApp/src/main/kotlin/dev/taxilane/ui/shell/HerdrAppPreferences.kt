package dev.taxilane.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.io.HerdrAppPreferenceRepository

class HerdrAppPreferences(private val repository: HerdrAppPreferenceRepository) {
    var deletesMergedBranches by mutableStateOf(repository.deletesMergedBranches())
        private set

    fun changeDeletesMergedBranches(deletes: Boolean) {
        deletesMergedBranches = deletes
        repository.saveDeletesMergedBranches(deletes)
    }

    companion object {
        val NONE = HerdrAppPreferences(HerdrAppPreferenceRepository.NONE)
    }
}

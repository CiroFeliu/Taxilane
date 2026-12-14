package dev.taxilane.infrastructure

import dev.taxilane.domain.io.HerdrAppPreferenceRepository

class JsonHerdrAppPreferenceRepository(
    private val settingsFile: JsonSettingsFile,
) : HerdrAppPreferenceRepository {

    override fun deletesMergedBranches(): Boolean = settingsFile.read().herdrAppDeletesMergedBranches

    override fun saveDeletesMergedBranches(deletes: Boolean) {
        settingsFile.update { it.copy(herdrAppDeletesMergedBranches = deletes) }
    }
}

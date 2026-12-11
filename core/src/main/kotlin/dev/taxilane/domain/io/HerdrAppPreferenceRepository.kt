package dev.taxilane.domain.io

interface HerdrAppPreferenceRepository {

    fun deletesMergedBranches(): Boolean

    fun saveDeletesMergedBranches(deletes: Boolean)

    companion object {
        val NONE: HerdrAppPreferenceRepository = object : HerdrAppPreferenceRepository {
            override fun deletesMergedBranches(): Boolean = false

            override fun saveDeletesMergedBranches(deletes: Boolean) = Unit
        }
    }
}

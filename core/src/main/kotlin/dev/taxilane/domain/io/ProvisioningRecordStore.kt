package dev.taxilane.domain.io

import dev.taxilane.domain.model.ProvisioningState

interface ProvisioningRecordStore {

    fun read(worktreePath: String): Map<String, List<String>>

    fun write(worktreePath: String, localFolders: Map<String, List<String>>)

    fun startProvisioning(worktreePath: String)

    fun markProvisioned(worktreePath: String)

    fun provisioningState(worktreePath: String): ProvisioningState

    fun isProvisioned(worktreePath: String): Boolean = provisioningState(worktreePath) == ProvisioningState.DONE

    fun clearProvisioned(worktreePath: String)

    fun startFolder(worktreePath: String, folder: String)

    fun endFolder(worktreePath: String, folder: String, complete: Boolean)

    fun isInterrupted(worktreePath: String, folder: String): Boolean

    companion object {
        val NONE = object : ProvisioningRecordStore {
            override fun read(worktreePath: String): Map<String, List<String>> = emptyMap()

            override fun write(worktreePath: String, localFolders: Map<String, List<String>>) = Unit

            override fun startProvisioning(worktreePath: String) = Unit

            override fun markProvisioned(worktreePath: String) = Unit

            override fun provisioningState(worktreePath: String): ProvisioningState = ProvisioningState.NONE

            override fun clearProvisioned(worktreePath: String) = Unit

            override fun startFolder(worktreePath: String, folder: String) = Unit

            override fun endFolder(worktreePath: String, folder: String, complete: Boolean) = Unit

            override fun isInterrupted(worktreePath: String, folder: String): Boolean = false
        }
    }
}

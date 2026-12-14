package dev.taxilane.domain.io

interface ProvisioningRecordStore {

    fun read(worktreePath: String): Map<String, List<String>>

    fun write(worktreePath: String, localFolders: Map<String, List<String>>)

    fun markProvisioned(worktreePath: String)

    fun isProvisioned(worktreePath: String): Boolean

    fun clearProvisioned(worktreePath: String)

    companion object {
        val NONE = object : ProvisioningRecordStore {
            override fun read(worktreePath: String): Map<String, List<String>> = emptyMap()

            override fun write(worktreePath: String, localFolders: Map<String, List<String>>) = Unit

            override fun markProvisioned(worktreePath: String) = Unit

            override fun isProvisioned(worktreePath: String): Boolean = false

            override fun clearProvisioned(worktreePath: String) = Unit
        }
    }
}

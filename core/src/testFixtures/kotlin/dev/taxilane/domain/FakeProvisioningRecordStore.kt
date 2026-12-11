package dev.taxilane.domain

import dev.taxilane.domain.io.ProvisioningRecordStore
import java.io.IOException

class FakeProvisioningRecordStore(
    initial: Map<String, Map<String, List<String>>> = emptyMap(),
    private val withoutAdminFolder: Set<String> = emptySet(),
) : ProvisioningRecordStore {

    private val records = initial.toMutableMap()
    private val provisioned = mutableSetOf<String>()
    var failWrites = false
    var failMarks = false
    var failClears = false

    init {
        require(records.keys.none { it in withoutAdminFolder }) { "a folder without a Git admin folder can't hold a record" }
    }

    override fun read(worktreePath: String): Map<String, List<String>> = records[worktreePath].orEmpty()

    override fun write(worktreePath: String, localFolders: Map<String, List<String>>) {
        if (failWrites) throw IOException("failed to write the record of $worktreePath")
        if (localFolders.isEmpty()) {
            records.remove(worktreePath)
            return
        }
        requireAdminFolder(worktreePath)
        records[worktreePath] = localFolders
    }

    override fun markProvisioned(worktreePath: String) {
        if (failMarks) throw IOException("failed to mark $worktreePath")
        requireAdminFolder(worktreePath)
        provisioned += worktreePath
    }

    override fun isProvisioned(worktreePath: String): Boolean = worktreePath in provisioned

    override fun clearProvisioned(worktreePath: String) {
        if (failClears) throw IOException("failed to clear the mark of $worktreePath")
        provisioned -= worktreePath
    }

    private fun requireAdminFolder(worktreePath: String) {
        if (worktreePath in withoutAdminFolder) throw IOException("$worktreePath has no Git admin folder")
    }
}

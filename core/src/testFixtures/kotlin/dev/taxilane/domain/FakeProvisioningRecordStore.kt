package dev.taxilane.domain

import dev.taxilane.domain.io.ProvisioningRecordStore
import java.io.IOException

class FakeProvisioningRecordStore(
    initial: Map<String, Map<String, List<String>>> = emptyMap(),
) : ProvisioningRecordStore {

    val records = initial.toMutableMap()
    val provisioned = mutableSetOf<String>()
    var failWrites = false
    var failMarks = false

    override fun read(worktreePath: String): Map<String, List<String>> = records[worktreePath].orEmpty()

    override fun write(worktreePath: String, localFolders: Map<String, List<String>>) {
        if (failWrites) throw IOException("failed to write the record of $worktreePath")
        records[worktreePath] = localFolders
    }

    override fun markProvisioned(worktreePath: String) {
        if (failMarks) throw IOException("failed to mark $worktreePath")
        provisioned += worktreePath
    }

    override fun isProvisioned(worktreePath: String): Boolean = worktreePath in provisioned
}

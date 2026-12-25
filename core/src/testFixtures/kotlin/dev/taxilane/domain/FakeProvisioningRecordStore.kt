package dev.taxilane.domain

import dev.taxilane.domain.io.ProcessLiveness
import dev.taxilane.domain.io.ProvisioningRecordStore
import dev.taxilane.domain.model.ProcessIdentity
import dev.taxilane.domain.model.ProvisioningState
import java.io.IOException

class FakeProvisioningRecordStore(
    initial: Map<String, Map<String, List<String>>> = emptyMap(),
    private val withoutAdminFolder: Set<String> = emptySet(),
    private val liveness: ProcessLiveness = FakeProcessLiveness(),
) : ProvisioningRecordStore {

    private val records = initial.toMutableMap()
    private val provisioned = mutableSetOf<String>()
    private val folders = mutableMapOf<Pair<String, String>, ProcessIdentity?>()
    private val inProgress = mutableMapOf<String, ProcessIdentity>()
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

    override fun startProvisioning(worktreePath: String) {
        if (worktreePath in provisioned) return
        requireMarkable(worktreePath)
        inProgress[worktreePath] = liveness.current()
    }

    override fun markProvisioned(worktreePath: String) {
        requireMarkable(worktreePath)
        inProgress -= worktreePath
        provisioned += worktreePath
    }

    override fun provisioningState(worktreePath: String): ProvisioningState = when {
        worktreePath in provisioned -> ProvisioningState.DONE
        inProgress[worktreePath]?.let(liveness::isAlive) == true -> ProvisioningState.IN_PROGRESS
        else -> ProvisioningState.NONE
    }

    override fun clearProvisioned(worktreePath: String) {
        if (failClears) throw IOException("failed to clear the mark of $worktreePath")
        provisioned -= worktreePath
        inProgress -= worktreePath
    }

    override fun startFolder(worktreePath: String, folder: String) {
        requireAdminFolder(worktreePath)
        folders[worktreePath to folder] = liveness.current()
    }

    override fun endFolder(worktreePath: String, folder: String, complete: Boolean) {
        if (worktreePath in withoutAdminFolder) return
        if (complete) folders -= worktreePath to folder else folders[worktreePath to folder] = null
    }

    override fun isInterrupted(worktreePath: String, folder: String): Boolean {
        val owner = folders[worktreePath to folder] ?: return worktreePath to folder in folders
        return !liveness.isAlive(owner)
    }

    private fun requireMarkable(worktreePath: String) {
        if (failMarks) throw IOException("failed to mark $worktreePath")
        requireAdminFolder(worktreePath)
    }

    private fun requireAdminFolder(worktreePath: String) {
        if (worktreePath in withoutAdminFolder) throw IOException("$worktreePath has no Git admin folder")
    }
}

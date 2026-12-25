package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.ProvisioningRecordStore
import dev.taxilane.domain.model.joinPath

class DependencyFolders(private val fileManager: FileManager, private val records: ProvisioningRecordStore) {

    fun isPresent(worktreePath: String, folder: String): Boolean =
        fileManager.exists(joinPath(worktreePath, folder)) && !records.isInterrupted(worktreePath, folder)

    fun isInterrupted(worktreePath: String, folder: String): Boolean =
        fileManager.exists(joinPath(worktreePath, folder)) && records.isInterrupted(worktreePath, folder)

    suspend fun <T> creating(worktreePath: String, folder: String, succeeded: (T) -> Boolean, create: suspend () -> T): T {
        val resuming = isInterrupted(worktreePath, folder)
        var complete = false
        records.startFolder(worktreePath, folder)
        try {
            val result = create()
            complete = !resuming || succeeded(result)
            return result
        } finally {
            records.endFolder(worktreePath, folder, complete)
        }
    }
}

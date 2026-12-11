package dev.taxilane.infrastructure

import dev.taxilane.domain.io.ProvisioningRecordStore
import dev.taxilane.domain.model.LegacyNames
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path

class NioProvisioningRecordStore : ProvisioningRecordStore {

    private val json = Json { prettyPrint = true }

    override fun read(worktreePath: String): Map<String, List<String>> = runCatching {
        val admin = adminDirectory(worktreePath) ?: return emptyMap()
        val file = listOf(RECORD_FILE_NAME, LegacyNames.PROVISIONING_RECORD).map(admin::resolve).firstOrNull(Files::isRegularFile)
            ?: return emptyMap()
        val folders = (Json.parseToJsonElement(Files.readString(file)) as? JsonObject)?.get(LOCAL_FOLDERS_FIELD) as? JsonObject
            ?: return emptyMap()
        folders.mapNotNull { (folder, files) ->
            (files as? JsonArray)?.let { array -> folder to array.mapNotNull { (it as? JsonPrimitive)?.stringOrNull() } }
        }.toMap()
    }.getOrDefault(emptyMap())

    override fun write(worktreePath: String, localFolders: Map<String, List<String>>) {
        val admin = adminDirectory(worktreePath)
        val file = admin?.resolve(RECORD_FILE_NAME)
        if (localFolders.isEmpty()) {
            file?.let(Files::deleteIfExists)
            admin?.let(::deleteLegacyRecord)
            return
        }
        if (file == null) throw IOException("$worktreePath has no Git admin folder")
        val content = JsonObject(
            mapOf(LOCAL_FOLDERS_FIELD to JsonObject(localFolders.mapValues { (_, files) -> JsonArray(files.map(::JsonPrimitive)) })),
        )
        writeAtomically(file, json.encodeToString(JsonElement.serializer(), content))
        deleteLegacyRecord(file.parent)
    }

    override fun markProvisioned(worktreePath: String) {
        val admin = adminDirectory(worktreePath) ?: throw IOException("$worktreePath has no Git admin folder")
        try {
            Files.createFile(admin.resolve(PROVISIONED_MARKER))
        } catch (_: FileAlreadyExistsException) {
        }
    }

    override fun clearProvisioned(worktreePath: String) {
        adminDirectory(worktreePath)?.let { Files.deleteIfExists(it.resolve(PROVISIONED_MARKER)) }
    }

    override fun isProvisioned(worktreePath: String): Boolean {
        val admin = adminDirectory(worktreePath) ?: return false
        return Files.isRegularFile(admin.resolve(PROVISIONED_MARKER))
    }

    private fun deleteLegacyRecord(adminDirectory: Path) {
        Files.deleteIfExists(adminDirectory.resolve(LegacyNames.PROVISIONING_RECORD))
    }

    private fun adminDirectory(worktreePath: String): Path? {
        val worktree = Path.of(worktreePath)
        val dotGit = worktree.resolve(".git")
        if (!Files.isRegularFile(dotGit)) return null
        val gitDir = Files.readAllLines(dotGit).firstOrNull { it.startsWith(GITDIR_PREFIX) }
            ?.let { it.removePrefix(GITDIR_PREFIX).trim().ifEmpty { null } }
            ?: return null
        val adminDirectory = worktree.resolve(gitDir).normalize()
        return adminDirectory.takeIf { Files.isDirectory(it) }
    }

    private companion object {
        const val RECORD_FILE_NAME = "taxilane-provisioning.json"
        const val PROVISIONED_MARKER = "taxilane-provisioned"
        const val LOCAL_FOLDERS_FIELD = "localFolders"
        const val GITDIR_PREFIX = "gitdir:"
    }
}

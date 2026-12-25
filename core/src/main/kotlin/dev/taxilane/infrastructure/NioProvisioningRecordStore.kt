package dev.taxilane.infrastructure

import dev.taxilane.domain.io.ProcessLiveness
import dev.taxilane.domain.io.ProvisioningRecordStore
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.ProcessIdentity
import dev.taxilane.domain.model.ProvisioningState
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

class NioProvisioningRecordStore(private val liveness: ProcessLiveness) : ProvisioningRecordStore {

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

    override fun startProvisioning(worktreePath: String) {
        if (isProvisioned(worktreePath)) return
        val owner = liveness.current()
        val content = Json.encodeToString(MarkerOwner.serializer(), MarkerOwner(owner.pid, owner.startedAt))
        writeAtomically(requiredAdminDirectory(worktreePath).resolve(PROVISIONED_MARKER)) { Files.writeString(it, content) }
    }

    override fun markProvisioned(worktreePath: String) {
        Files.write(requiredAdminDirectory(worktreePath).resolve(PROVISIONED_MARKER), ByteArray(0))
    }

    override fun clearProvisioned(worktreePath: String) {
        adminDirectory(worktreePath)?.let { Files.deleteIfExists(it.resolve(PROVISIONED_MARKER)) }
    }

    override fun provisioningState(worktreePath: String): ProvisioningState {
        val marker = adminDirectory(worktreePath)?.resolve(PROVISIONED_MARKER)
        if (marker == null || !Files.isRegularFile(marker)) return ProvisioningState.NONE
        val owner = ownerOf(marker)
        return when {
            owner == null -> ProvisioningState.DONE
            liveness.isAlive(owner) -> ProvisioningState.IN_PROGRESS
            else -> ProvisioningState.NONE
        }
    }

    override fun startFolder(worktreePath: String, folder: String) {
        val owner = liveness.current()
        writeFolders(requiredAdminDirectory(worktreePath)) { it + (folder to MarkerOwner(owner.pid, owner.startedAt)) }
    }

    override fun endFolder(worktreePath: String, folder: String, complete: Boolean) {
        adminDirectory(worktreePath)?.let { admin -> writeFolders(admin) { if (complete) it - folder else it + (folder to null) } }
    }

    override fun isInterrupted(worktreePath: String, folder: String): Boolean {
        val folders = adminDirectory(worktreePath)?.let(::readFolders).orEmpty()
        val owner = folders[folder] ?: return folder in folders
        return !liveness.isAlive(ProcessIdentity(owner.pid, owner.startedAt))
    }

    private companion object {
        const val RECORD_FILE_NAME = "taxilane-provisioning.json"
        const val PROVISIONED_MARKER = "taxilane-provisioned"
        const val LOCAL_FOLDERS_FIELD = "localFolders"
    }
}

@Serializable
private data class MarkerOwner(val pid: Long, val startedAt: Long?)

private fun ownerOf(marker: Path): ProcessIdentity? =
    runCatching { Json.decodeFromString(MarkerOwner.serializer(), Files.readString(marker)) }
        .map { ProcessIdentity(it.pid, it.startedAt) }
        .getOrNull()

private const val FOLDERS_FILE_NAME = "taxilane-folders-in-progress.json"

private val FOLDERS_SERIALIZER = MapSerializer(String.serializer(), MarkerOwner.serializer().nullable)

private fun readFolders(adminDirectory: Path): Map<String, MarkerOwner?> =
    runCatching { Json.decodeFromString(FOLDERS_SERIALIZER, Files.readString(adminDirectory.resolve(FOLDERS_FILE_NAME))) }.getOrDefault(emptyMap())

private fun writeFolders(adminDirectory: Path, transform: (Map<String, MarkerOwner?>) -> Map<String, MarkerOwner?>) {
    val file = adminDirectory.resolve(FOLDERS_FILE_NAME)
    val folders = transform(readFolders(adminDirectory))
    if (folders.isEmpty()) Files.deleteIfExists(file) else writeAtomically(file, Json.encodeToString(FOLDERS_SERIALIZER, folders))
}

private fun requiredAdminDirectory(worktreePath: String): Path =
    adminDirectory(worktreePath) ?: throw IOException("$worktreePath has no Git admin folder")

private fun deleteLegacyRecord(adminDirectory: Path) {
    Files.deleteIfExists(adminDirectory.resolve(LegacyNames.PROVISIONING_RECORD))
}

private fun adminDirectory(worktreePath: String): Path? {
    val worktree = Path.of(worktreePath)
    val dotGit = worktree.resolve(".git")
    if (!Files.isRegularFile(dotGit)) return null
    val gitDir = Files.readAllLines(dotGit).firstOrNull { it.startsWith(GITDIR_PREFIX) }?.let { it.removePrefix(GITDIR_PREFIX).trim() }.orEmpty()
    return worktree.resolve(gitDir).normalize().takeIf { gitDir.isNotEmpty() && Files.isDirectory(it) }
}

private const val GITDIR_PREFIX = "gitdir:"

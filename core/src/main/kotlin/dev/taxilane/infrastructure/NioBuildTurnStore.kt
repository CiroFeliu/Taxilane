package dev.taxilane.infrastructure

import dev.taxilane.domain.io.BuildTurnStore
import dev.taxilane.domain.model.BuildSize
import dev.taxilane.domain.model.BuildSlot
import dev.taxilane.domain.model.ProcessIdentity
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText

class NioBuildTurnStore(
    private val machineDirectory: Path,
) : BuildTurnStore {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    override fun read(): List<BuildSlot> {
        val file = slotsFile()
        if (!file.exists()) return emptyList()
        return try {
            json.decodeFromString(SlotsFile.serializer(), file.readText()).slots.map { it.toSlot() }
        } catch (_: SerializationException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    override fun write(slots: List<BuildSlot>) {
        val file = slotsFile()
        if (slots.isEmpty()) {
            Files.deleteIfExists(file)
            return
        }
        writeAtomically(file, json.encodeToString(SlotsFile.serializer(), SlotsFile(slots.map { it.toEntry() })))
    }

    private fun slotsFile(): Path = machineDirectory.resolve(SLOTS_FILE_NAME)

    @Serializable
    internal data class SlotsFile(val slots: List<SlotEntry>)

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    internal data class SlotEntry(
        val id: String,
        val adminDirectory: String,
        val worktreePath: String,
        val command: String,
        val since: Long,
        val pid: Long,
        val processStartedAt: Long?,
        @EncodeDefault(EncodeDefault.Mode.ALWAYS) val size: String? = null,
    ) {
        fun toSlot() =
            BuildSlot(id, adminDirectory, worktreePath, command, since, ProcessIdentity(pid, processStartedAt), BuildSize.of(size))
    }

    private fun BuildSlot.toEntry() =
        SlotEntry(id, adminDirectory, worktreePath, command, since, process.pid, process.startedAt, size.key)

    companion object {
        const val SLOTS_FILE_NAME = "build-turns.json"
    }
}

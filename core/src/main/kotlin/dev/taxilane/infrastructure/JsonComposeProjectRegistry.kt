package dev.taxilane.infrastructure

import dev.taxilane.domain.io.ComposeProjectRegistry
import dev.taxilane.domain.io.ComposeRegistryEntry
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText

class JsonComposeProjectRegistry(
    private val storagePath: Path,
) : ComposeProjectRegistry {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun entries(repositoryPath: String): List<ComposeRegistryEntry> =
        read().repositories[keyOf(repositoryPath)].orEmpty().map { ComposeRegistryEntry(it.project, it.worktreePath) }

    override fun record(repositoryPath: String, entry: ComposeRegistryEntry) {
        val stored = StoredEntry(entry.project, entry.worktreePath)
        update { repositories ->
            val key = keyOf(repositoryPath)
            val current = repositories[key].orEmpty()
            if (stored in current) return@update repositories
            repositories + (key to current + stored)
        }
    }

    override fun drop(repositoryPath: String, projects: Set<String>) {
        if (projects.isEmpty()) return
        removeEntries(repositoryPath) { it.project in projects }
    }

    override fun forget(repositoryPath: String, entries: Set<ComposeRegistryEntry>) {
        if (entries.isEmpty()) return
        val forgotten = entries.map { StoredEntry(it.project, it.worktreePath) }.toSet()
        removeEntries(repositoryPath) { it in forgotten }
    }

    private fun removeEntries(repositoryPath: String, gone: (StoredEntry) -> Boolean) {
        update { repositories ->
            val key = keyOf(repositoryPath)
            val kept = repositories[key].orEmpty().filterNot(gone)
            if (kept.isEmpty()) repositories - key else repositories + (key to kept)
        }
    }

    override fun recordedElsewhere(repositoryPath: String): Set<String> {
        val key = keyOf(repositoryPath)
        return read().repositories.filterKeys { it != key && Path.of(it).exists() }.values.flatten().map { it.project }.toSet()
    }

    private fun update(change: (Map<String, List<StoredEntry>>) -> Map<String, List<StoredEntry>>) {
        LocalFileLock.withLock(storagePath) {
            val current = read()
            val changed = change(current.repositories)
            if (changed != current.repositories) write(current.copy(repositories = changed))
        }
    }

    private fun read(): Store {
        if (!storagePath.exists()) return Store()
        val text = runCatching { storagePath.readText() }.getOrDefault("")
        if (text.isBlank()) return Store()
        return try {
            json.decodeFromString<Store>(text)
        } catch (_: SerializationException) {
            Store()
        } catch (_: IllegalArgumentException) {
            Store()
        }
    }

    private fun write(store: Store) {
        writeAtomically(storagePath, json.encodeToString(store))
    }

    private fun keyOf(repository: String): String {
        val path = Path.of(repository)
        return runCatching { path.toRealPath() }.getOrDefault(path.toAbsolutePath().normalize()).toString()
    }

    @Serializable
    internal data class Store(val repositories: Map<String, List<StoredEntry>> = emptyMap())

    @Serializable
    internal data class StoredEntry(val project: String, val worktreePath: String)
}

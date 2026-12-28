package dev.taxilane.domain

import dev.taxilane.domain.io.ComposeProjectRegistry
import dev.taxilane.domain.io.ComposeRegistryEntry

class FakeComposeProjectRegistry(
    initial: Map<String, List<ComposeRegistryEntry>> = emptyMap(),
    var failing: Boolean = false,
) : ComposeProjectRegistry {

    val recorded = initial.mapValues { it.value.toMutableList() }.toMutableMap()

    override fun entries(repositoryPath: String): List<ComposeRegistryEntry> = recorded[repositoryPath].orEmpty().toList()

    override fun record(repositoryPath: String, entry: ComposeRegistryEntry) {
        if (failing) throw IllegalStateException("registry not writable")
        val entries = recorded.getOrPut(repositoryPath) { mutableListOf() }
        if (entry !in entries) entries += entry
    }

    override fun drop(repositoryPath: String, projects: Set<String>) {
        if (failing) throw IllegalStateException("registry not writable")
        recorded[repositoryPath]?.removeAll { it.project in projects }
    }

    override fun forget(repositoryPath: String, entries: Set<ComposeRegistryEntry>) {
        if (failing) throw IllegalStateException("registry not writable")
        recorded[repositoryPath]?.removeAll { it in entries }
    }

    override fun recordedElsewhere(repositoryPath: String): Set<String> =
        recorded.filterKeys { it != repositoryPath }.values.flatten().map { it.project }.toSet()

    override fun release(repositoryPath: String, entries: Set<ComposeRegistryEntry>): Set<String> {
        if (failing) throw IllegalStateException("registry not writable")
        val elsewhere = recordedElsewhere(repositoryPath)
        recorded[repositoryPath]?.removeAll { it in entries && it.project in elsewhere }
        return elsewhere
    }
}

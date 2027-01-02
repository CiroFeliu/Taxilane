package dev.taxilane.domain.io

data class ComposeRegistryEntry(val project: String, val worktreePath: String)

interface ComposeProjectRegistry {

    fun entries(repositoryPath: String): List<ComposeRegistryEntry>

    fun record(repositoryPath: String, entry: ComposeRegistryEntry)

    fun drop(repositoryPath: String, projects: Set<String>)

    fun forget(repositoryPath: String, entries: Set<ComposeRegistryEntry>)

    fun recordedElsewhere(repositoryPath: String): Set<String>

    fun release(repositoryPath: String, entries: Set<ComposeRegistryEntry>): Set<String>
}

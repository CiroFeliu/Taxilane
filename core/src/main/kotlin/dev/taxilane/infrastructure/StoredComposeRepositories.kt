package dev.taxilane.infrastructure

import dev.taxilane.domain.model.folderIsGone
import dev.taxilane.infrastructure.JsonComposeProjectRegistry.StoredEntry

internal fun withoutEntries(
    repositories: Map<String, List<StoredEntry>>,
    key: String,
    gone: (StoredEntry) -> Boolean,
): Map<String, List<StoredEntry>> {
    val kept = repositories[key].orEmpty().filterNot(gone)
    return if (kept.isEmpty()) repositories - key else repositories + (key to kept)
}

internal fun recordedOutside(repositories: Map<String, List<StoredEntry>>, key: String): Set<String> =
    repositories.filterKeys { it != key && !folderIsGone(it) }.values.flatten().map { it.project }.toSet()

package dev.taxilane.ui.multirepo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.model.KnownMultirepos
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoUnavailability
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.UnavailableMultirepo
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

class MultirepoCatalog(
    private val background: CoroutineContext = EmptyCoroutineContext,
    private val known: () -> KnownMultirepos,
) {
    private var refreshes = 0

    var multirepos by mutableStateOf<List<Multirepo>>(emptyList())
        private set
    var unavailable by mutableStateOf<List<UnavailableMultirepo>>(emptyList())
        private set

    fun read(): KnownMultirepos = runCatching(known).getOrDefault(KnownMultirepos())

    suspend fun readAhead(): KnownMultirepos? {
        val before = refreshes
        return withContext(background) { read() }.takeIf { refreshes == before }
    }

    fun refresh(loaded: KnownMultirepos = read()) {
        refreshes++
        val kept = loaded.unavailable.filter { it.reason is MultirepoUnavailability.ReadFailed }.mapNotNull { find(it.folder) }
        val keptFolders = kept.map { it.folder }.toSet()
        val available = (loaded.available + kept).sortedBy { it.name.lowercase() }
        val unreachable = loaded.unavailable.filter { it.folder !in keptFolders }.sortedBy { it.name.lowercase() }
        if (available != multirepos) multirepos = available
        if (unreachable != unavailable) unavailable = unreachable
    }

    fun find(folder: String): Multirepo? = multirepos.firstOrNull { it.folder == folder }

    fun findUnavailable(folder: String): UnavailableMultirepo? = unavailable.firstOrNull { it.folder == folder }
}

data class MultirepoMembership(val multirepo: Multirepo, val aliases: Map<String, String>) {
    val folder: String get() = multirepo.folder
    val name: String get() = multirepo.shownName

    fun aliasOf(projectId: String): String? = aliases[projectId]

    fun projectIdOf(alias: String): String? = aliases.entries.firstOrNull { it.value == alias }?.key
}

fun multirepoMemberships(multirepos: List<Multirepo>, projects: List<Project>): List<MultirepoMembership> =
    multirepos.map { multirepo ->
        MultirepoMembership(
            multirepo,
            if (!multirepo.approved) {
                emptyMap()
            } else {
                projects.mapNotNull { project -> multirepo.aliasOf(project.config.baseRepositoryPath)?.let { project.id to it } }.toMap()
            },
        )
    }

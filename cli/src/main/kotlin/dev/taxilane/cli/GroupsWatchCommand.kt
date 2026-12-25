package dev.taxilane.cli

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.usecase.AgentDetection
import dev.taxilane.domain.usecase.GroupsGit
import dev.taxilane.domain.usecase.MultirepoMember
import dev.taxilane.domain.usecase.ReadGroupsUseCase
import kotlin.time.TimeSource

internal class GroupsWatchCommand(
    private val readGroups: ReadGroupsUseCase,
    private val fileManager: FileManager,
    private val output: WatchOutput,
    private val clock: TimeSource,
) {
    private val git = WatchedRead<GroupsGit> { it.isComplete }
    private var detection = AgentDetection.NONE

    suspend fun run(multirepo: Multirepo, members: List<MultirepoMember>, intervalSeconds: Int): Int {
        val document = output.Document()
        return output.repeat(intervalSeconds) {
            val state = readGroups.withAgents(git.refresh(fingerprint(members), clock) { readGroups.readGit(members) }, detection)
            detection = state.detection
            document.print(groupStatusJson(multirepo, state))
        }
    }

    private suspend fun fingerprint(members: List<MultirepoMember>): List<Pair<String, Long>> {
        val fingerprints = members.map { member -> gitFingerprint(member.config, fileManager).map { (path, stamp) -> "${member.alias}/$path" to stamp } }
        return if (fingerprints.any { it.isEmpty() }) emptyList() else fingerprints.flatten()
    }
}

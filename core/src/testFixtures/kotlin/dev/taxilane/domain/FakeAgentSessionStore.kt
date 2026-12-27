package dev.taxilane.domain

import dev.taxilane.domain.io.AgentSessionStore
import dev.taxilane.domain.model.AgentSessionRecord

class FakeAgentSessionStore(initial: Map<String, List<AgentSessionRecord>> = emptyMap()) : AgentSessionStore {

    val records: MutableMap<String, MutableList<AgentSessionRecord>> =
        initial.mapValues { it.value.toMutableList() }.toMutableMap()

    var transcripts: Map<String, Long> = emptyMap()

    var conversations: Map<String, Long> = emptyMap()

    override fun write(worktreePath: String, record: AgentSessionRecord) {
        val sessions = records.getOrPut(worktreePath) { mutableListOf() }
        sessions.removeAll { it.sessionId == record.sessionId }
        sessions += record
    }

    override fun remove(worktreePath: String, sessionId: String) {
        records[worktreePath]?.removeAll { it.sessionId == sessionId }
    }

    override fun list(worktreePath: String): List<AgentSessionRecord> = records[worktreePath].orEmpty().toList()

    override fun transcriptWrittenAt(transcriptPath: String): Long? = transcripts[transcriptPath]

    override fun conversationMovedAt(transcriptPath: String): Long? = conversations[transcriptPath]
}

package dev.taxilane.infrastructure

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.io.RandomAccessFile
import java.time.Instant

internal class ClaudeTranscript(path: String) {

    private val file = File(path)

    fun writtenAt(): Long? = file.lastModified().takeIf { it > 0 }

    fun conversationMovedAt(): Long? =
        runCatching { tail() }.getOrDefault("").lines().asReversed().firstNotNullOfOrNull(::conversationTime)

    private fun tail(): String = RandomAccessFile(file, "r").use { transcript ->
        val length = transcript.length()
        val bytes = ByteArray(minOf(length, TAIL_BYTES).toInt())
        transcript.seek(length - bytes.size)
        transcript.readFully(bytes)
        bytes.decodeToString()
    }

    private fun conversationTime(line: String): Long? = runCatching {
        val entry = Json.parseToJsonElement(line).jsonObject
        val inConversation = entry.text("type") in CONVERSATION && (entry["isSidechain"] as? JsonPrimitive)?.booleanOrNull != true
        Instant.parse(entry.text("timestamp")).toEpochMilli().takeIf { inConversation }
    }.getOrNull()

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.content

    companion object {
        const val TAIL_BYTES = 512L * 1024
        private val CONVERSATION = setOf("user", "assistant")
    }
}

package dev.taxilane.infrastructure

import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import kotlin.io.path.deleteIfExists
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClaudeTranscriptTest {

    private val file: Path = Files.createTempFile("transcript", ".jsonl")

    @AfterTest
    fun cleanUp() {
        file.deleteIfExists()
    }

    private fun entry(type: String, millis: Long, extra: String = "") =
        """{"type":"$type"$extra,"timestamp":"${Instant.ofEpochMilli(millis)}"}""" + "\n"

    private fun movedAt(vararg entries: String): Long? {
        file.writeText(entries.joinToString(""))
        return ClaudeTranscript(file.toString()).conversationMovedAt()
    }

    @Test
    fun `the last prompt or answer says when the conversation moved`() {
        assertEquals(2_000, movedAt(entry("user", 1_000), entry("assistant", 2_000)))
        assertEquals(3_000, movedAt(entry("assistant", 2_000), entry("user", 3_000)))
    }

    @Test
    fun `summaries, titles and a subagent's own entries aren't the conversation`() {
        val later = arrayOf(
            entry("system", 5_000, ""","subtype":"away_summary""""),
            """{"type":"ai-title"}""" + "\n",
            entry("assistant", 7_000, ""","isSidechain":true"""),
        )

        assertEquals(2_000, movedAt(entry("assistant", 2_000, ""","isSidechain":false"""), *later))
    }

    @Test
    fun `an entry marked as meta can start a turn`() {
        assertEquals(6_000, movedAt(entry("assistant", 2_000), entry("user", 6_000, ""","isMeta":true""")))
    }

    @Test
    fun `broken lines and entries without a time are skipped`() {
        val broken = arrayOf("[1]\n", """{"type":["user"]}""" + "\n", """{"type":"user"}""" + "\n", """{"type":"user","timestamp":"soon"}""" + "\n", """{"type":"assis""")

        assertEquals(2_000, movedAt(entry("assistant", 2_000), *broken))
    }

    @Test
    fun `only the end of a long transcript is read`() {
        val filler = """{"type":"system","content":"${"x".repeat(ClaudeTranscript.TAIL_BYTES.toInt())}"}""" + "\n"

        assertEquals(2_000, movedAt(filler, entry("assistant", 2_000)))
        assertNull(movedAt(entry("assistant", 2_000), filler))
    }

    @Test
    fun `a transcript without conversation or missing says nothing`() {
        assertNull(movedAt())
        assertNull(movedAt(entry("system", 1_000)))
        assertTrue((ClaudeTranscript(file.toString()).writtenAt() ?: 0) > 0)
        file.deleteIfExists()
        assertNull(ClaudeTranscript(file.toString()).conversationMovedAt())
        assertNull(ClaudeTranscript(file.toString()).writtenAt())
    }
}

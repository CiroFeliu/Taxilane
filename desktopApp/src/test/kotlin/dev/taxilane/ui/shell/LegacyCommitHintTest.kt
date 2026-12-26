package dev.taxilane.ui.shell

import dev.taxilane.domain.model.LegacyMigrationReport
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.SpanishStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LegacyCommitHintTest {

    private fun report(changed: List<String>, removed: List<String>) =
        LegacyMigrationReport(emptyList(), emptyList(), emptyList(), emptyList(), changed, removed)

    @Test
    fun `the hint names the changed files and the removed ones in each language`() {
        val both = report(listOf("/r/.taxilane.json", "/r/.claude/settings.json"), listOf("/r/.shogunai.json"))

        assertEquals("Commit /r/.taxilane.json, /r/.claude/settings.json and the removal of /r/.shogunai.json.", legacyCommitHint(both, EnglishStrings))
        assertEquals("Haz commit de /r/.taxilane.json, /r/.claude/settings.json y del borrado de /r/.shogunai.json.", legacyCommitHint(both, SpanishStrings))
    }

    @Test
    fun `only changed or only removed files are named on their own and nothing gives no hint`() {
        assertEquals("Commit /r/.claude/settings.json.", legacyCommitHint(report(listOf("/r/.claude/settings.json"), emptyList()), EnglishStrings))
        assertEquals("Commit the removal of /r/.shogunai.json.", legacyCommitHint(report(emptyList(), listOf("/r/.shogunai.json")), EnglishStrings))
        assertNull(legacyCommitHint(report(emptyList(), emptyList()), EnglishStrings))
    }

    @Test
    fun `the notes add the restart line after the commit hint only when a restart is needed`() {
        val restart = report(listOf("/r/.taxilane.json"), emptyList()).copy(restartNeeded = true)

        assertEquals(listOf("Commit /r/.taxilane.json.", EnglishStrings.leftoversRestart), legacyMigrationNotes(restart, EnglishStrings))
        assertEquals(listOf("Reinicia el terminal y Claude Code para que vean el comando taxilane."), legacyMigrationNotes(report(emptyList(), emptyList()).copy(restartNeeded = true), SpanishStrings))
        assertEquals(emptyList(), legacyMigrationNotes(report(emptyList(), emptyList()), EnglishStrings))
    }

    @Test
    fun `the hint escapes the invisible characters of the files`() {
        val odd = report(listOf("/r/a\u202Eb"), listOf("/r/c\u3164"))

        assertEquals("Commit /r/a\\u202eb and the removal of /r/c\\u3164.", legacyCommitHint(odd, EnglishStrings))
    }
}

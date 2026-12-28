package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClaudeExecutableTest {

    @Test
    fun `an executable named claude counts with either separator`() {
        assertTrue(isClaudeExecutable("claude"))
        assertTrue(isClaudeExecutable("/usr/local/bin/claude"))
        assertTrue(isClaudeExecutable("C:\\Users\\dev\\.local\\bin\\claude.exe"))
    }

    @Test
    fun `the versioned file of the native installation counts`() {
        assertTrue(isClaudeExecutable("/home/dev/.local/share/claude/versions/2.1.50"))
        assertTrue(isClaudeExecutable("/home/dev/.local/share/claude/versions/2.1.50 (deleted)"))
        assertTrue(isClaudeExecutable("C:\\Users\\dev\\.local\\share\\claude\\versions\\2.1.50"))
    }

    @Test
    fun `another program doesn't count`() {
        assertFalse(isClaudeExecutable(""))
        assertFalse(isClaudeExecutable("/usr/bin/zsh"))
        assertFalse(isClaudeExecutable("/opt/claude/versions/2.1.50/node"))
        assertFalse(isClaudeExecutable("/opt/tools/versions/2.1.50"))
        assertFalse(isClaudeExecutable("/usr/local/bin/claude-wrapper"))
    }
}

package dev.taxilane.domain.model

private val CLAUDE_EXECUTABLE_NAMES = setOf("claude", "claude.exe")
private val NATIVE_VERSIONS_FOLDER = listOf("claude", "versions")

fun isClaudeExecutable(command: String): Boolean {
    val segments = command.replace('\\', '/').split('/')
    return segments.last() in CLAUDE_EXECUTABLE_NAMES || segments.dropLast(1).takeLast(2) == NATIVE_VERSIONS_FOLDER
}

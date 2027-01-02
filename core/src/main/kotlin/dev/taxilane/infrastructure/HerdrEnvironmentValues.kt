package dev.taxilane.infrastructure

import dev.taxilane.domain.model.Redactor

internal class HerdrEnvironmentValues(command: List<String>) {

    private val assignments = command.indices.filter { it > 0 && command[it - 1] == FLAG && SEPARATOR in command[it] }.toSet()

    private val values = HiddenValues(assignments.map { command[it].substringAfter(SEPARATOR, "") }, jsonDepth = 1, also = ::rustDebug)

    val shownCommand: List<String> = command.mapIndexed { index, argument ->
        if (index in assignments) argument.substringBefore(SEPARATOR) + SEPARATOR + HIDDEN else argument
    }

    fun hide(text: String): String = values.hide(text)

    private fun rustDebug(value: String): String = value.map { char ->
        when {
            char == '"' || char == '\\' -> "\\$char"
            char == '\n' -> "\\n"
            char == '\r' -> "\\r"
            char == '\t' -> "\\t"
            char.isISOControl() -> "\\u{${char.code.toString(HEXADECIMAL)}}"
            else -> char.toString()
        }
    }.joinToString("")

    companion object {
        const val FLAG = "--env"
        const val HIDDEN = Redactor.HIDDEN_PLACEHOLDER
        private const val SEPARATOR = '='
        private const val HEXADECIMAL = 16
    }
}

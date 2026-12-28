package dev.taxilane.infrastructure

import dev.taxilane.domain.model.HIDDEN_VALUE

internal class HerdrEnvironmentValues(command: List<String>) {

    private val assignments = command.indices.filter { it > 0 && command[it - 1] == FLAG }.toSet()

    private val values = HiddenValues(assignments.map { command[it].substringAfter(SEPARATOR, "") }, jsonDepth = 1)

    val shownCommand: List<String> = command.mapIndexed { index, argument ->
        if (index in assignments) argument.substringBefore(SEPARATOR) + SEPARATOR + HIDDEN else argument
    }

    fun hide(text: String): String = values.hide(text)

    companion object {
        const val FLAG = "--env"
        const val HIDDEN = HIDDEN_VALUE
        private const val SEPARATOR = '='
    }
}

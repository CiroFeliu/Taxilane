package dev.taxilane.infrastructure

import kotlinx.serialization.json.JsonPrimitive

internal class HerdrEnvironmentValues(command: List<String>) {

    private val assignments = command.indices.filter { it > 0 && command[it - 1] == FLAG }.toSet()

    private val forms = assignments.map { command[it].substringAfter(SEPARATOR, "") }
        .flatMap { value -> listOf(value, value.trim()) }
        .flatMap { value -> listOf(value, JsonPrimitive(value).toString().removeSurrounding("\"")) }
        .filter { it.isNotEmpty() }
        .distinct()

    val shownCommand: List<String> = command.mapIndexed { index, argument ->
        if (index in assignments) argument.substringBefore(SEPARATOR) + SEPARATOR + HIDDEN else argument
    }

    fun hide(text: String): String {
        val hidden = BooleanArray(text.length)
        forms.forEach { form ->
            var start = text.indexOf(form)
            while (start >= 0) {
                hidden.fill(true, start, start + form.length)
                start = text.indexOf(form, start + 1)
            }
        }
        return text.indices.joinToString("") { index ->
            when {
                !hidden[index] -> text[index].toString()
                index == 0 || !hidden[index - 1] -> HIDDEN
                else -> ""
            }
        }
    }

    companion object {
        const val FLAG = "--env"
        const val HIDDEN = "<hidden>"
        private const val SEPARATOR = '='
    }
}

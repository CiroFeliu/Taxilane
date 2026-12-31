package dev.taxilane.infrastructure

import dev.taxilane.domain.model.PathFinder
import dev.taxilane.domain.model.Redactor
import kotlinx.serialization.json.JsonPrimitive

internal class HerdrEnvironmentValues(command: List<String>) {

    private val assignments = command.indices.filter { it > 0 && command[it - 1] == FLAG && SEPARATOR in command[it] }.toSet()

    private val forms = assignments.map { command[it].substringAfter(SEPARATOR, "") }
        .flatMap { value -> listOf(value, value.trim()) }
        .flatMap { value -> listOf(value, JsonPrimitive(value).toString().removeSurrounding("\""), rustDebug(value)) }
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
        val masked = String(CharArray(text.length) { if (hidden[it]) MASK else text[it] })
        NAME.findAll(text).map { it.range }.filter { name -> name.any { hidden[it] } }.forEach { hidden.fill(true, it.first, it.last + 1) }
        (paths(text) + paths(masked)).filter { path -> (maxOf(0, path.first - lead(text, path.first))..path.last).any { hidden[it] } }.forEach { hidden.fill(true, it.first, it.last + 1) }
        return text.indices.joinToString("") { index ->
            when {
                !hidden[index] -> text[index].toString()
                index == 0 || !hidden[index - 1] -> HIDDEN
                else -> ""
            }
        }
    }

    private fun paths(text: String): List<IntRange> = LINE.findAll(text).toList().flatMap { line ->
        PATHS.ranges(line.value).map { (it.first + line.range.first)..(it.last + line.range.first) }
    }

    private fun lead(text: String, path: Int): Int =
        if (text.regionMatches(path - FILE_SCHEME.length, FILE_SCHEME, 0, FILE_SCHEME.length)) FILE_SCHEME.length else 1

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
        private const val MASK = 'x'
        private const val FILE_SCHEME = "file:"
        private const val HEXADECIMAL = 16
        private val NAME = Regex("[\\p{L}\\p{M}\\p{N}_./\\\\-]+")
        private val LINE = Regex("[^\\r\\n]+")
        private val PATHS = PathFinder(emptyList(), emptyList())
    }
}

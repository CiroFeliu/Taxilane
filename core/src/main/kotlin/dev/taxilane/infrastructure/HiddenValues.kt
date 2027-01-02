package dev.taxilane.infrastructure

import dev.taxilane.domain.model.AgentLaunchLine
import dev.taxilane.domain.model.PathFinder
import dev.taxilane.domain.model.Redactor
import kotlinx.serialization.json.JsonPrimitive

internal class HiddenValues(values: List<String>, jsonDepth: Int, also: (String) -> String = { it }) {

    private val forms = values.flatMap { value -> listOf(value, value.trim()) }
        .flatMap { value -> generateSequence(listOf(value)) { forms -> forms.flatMap(::escapedAsJson) }.take(jsonDepth + 1).flatten() + also(value) }
        .filter { it.isNotEmpty() }
        .distinct()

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
                index == 0 || !hidden[index - 1] -> Redactor.HIDDEN_PLACEHOLDER
                else -> ""
            }
        }
    }

    private fun paths(text: String): List<IntRange> = LINE.findAll(text).toList().flatMap { line ->
        PATHS.ranges(line.value).map { (it.first + line.range.first)..(it.last + line.range.first) }
    }

    private fun lead(text: String, path: Int): Int =
        if (text.regionMatches(path - FILE_SCHEME.length, FILE_SCHEME, 0, FILE_SCHEME.length)) FILE_SCHEME.length else 1

    companion object {
        private const val LAUNCH_LINE_JSON_DEPTH = 2
        private const val MASK = 'x'
        private const val FILE_SCHEME = "file:"
        private val NAME = Regex("[\\p{L}\\p{M}\\p{N}_./\\\\-]+")
        private val LINE = Regex("[^\\r\\n]+")
        private val PATHS = PathFinder(emptyList(), emptyList())
        val NONE = HiddenValues(emptyList(), 0)

        fun of(line: AgentLaunchLine): HiddenValues = HiddenValues(line.values, LAUNCH_LINE_JSON_DEPTH)

        private fun escapedAsJson(value: String): List<String> {
            val escaped = JsonPrimitive(value).toString().removeSurrounding("\"")
            return listOf(escaped, escaped.replace("/", "\\/"))
        }
    }
}

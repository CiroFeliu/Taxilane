package dev.taxilane.infrastructure

import dev.taxilane.domain.model.AgentLaunchLine
import dev.taxilane.domain.model.HIDDEN_VALUE
import kotlinx.serialization.json.JsonPrimitive

internal class HiddenValues(values: List<String>, jsonDepth: Int) {

    private val forms = values.flatMap { value -> listOf(value, value.trim()) }
        .flatMap { value -> generateSequence(listOf(value)) { forms -> forms.flatMap(::escapedAsJson) }.take(jsonDepth + 1).flatten() }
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
        return text.indices.joinToString("") { index ->
            when {
                !hidden[index] -> text[index].toString()
                index == 0 || !hidden[index - 1] -> HIDDEN_VALUE
                else -> ""
            }
        }
    }

    companion object {
        private const val LAUNCH_LINE_JSON_DEPTH = 2
        val NONE = HiddenValues(emptyList(), 0)

        fun of(line: AgentLaunchLine): HiddenValues = HiddenValues(line.values, LAUNCH_LINE_JSON_DEPTH)

        private fun escapedAsJson(value: String): List<String> {
            val escaped = JsonPrimitive(value).toString().removeSurrounding("\"")
            return listOf(escaped, escaped.replace("/", "\\/"))
        }
    }
}

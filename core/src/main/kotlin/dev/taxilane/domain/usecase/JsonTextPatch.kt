package dev.taxilane.domain.usecase

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object JsonTextPatch {

    private const val DEFAULT_INDENT = "  "

    fun write(original: String?, updated: JsonObject): String {
        if (original.isNullOrBlank()) return JsonLayout(DEFAULT_INDENT, "\n").render(updated, 0) + "\n"
        val scanner = JsonTextScanner(original)
        return runCatching { patched(scanner, updated) }.getOrElse { fullRender(original, updated) }
    }

    private fun patched(scanner: JsonTextScanner, updated: JsonObject): String {
        val root = scanner.skipWhitespace(0)
        val old = Json.parseToJsonElement(scanner.text).jsonObject
        val edits = mutableListOf<TextEdit>()
        ObjectPatch(scanner, layoutOf(scanner, root), edits).patch(root, old, updated, 0)
        return edits.sortedByDescending { it.start }.fold(scanner.text) { text, edit -> text.replaceRange(edit.start, edit.end, edit.replacement) }
    }

    private fun fullRender(original: String, updated: JsonObject): String {
        val text = JsonLayout(DEFAULT_INDENT, "\n").render(updated, 0)
        return if (original.endsWith("\n")) text + "\n" else text
    }

    private fun layoutOf(scanner: JsonTextScanner, root: Int): JsonLayout {
        val text = scanner.text
        val newline = if (text.contains("\r\n")) "\r\n" else "\n"
        val lines = text.lines().drop(1)
        if (lines.isEmpty() && scanner.members(root).members.isNotEmpty()) return JsonLayout(null, newline)
        val indents = lines.map { line -> line.takeWhile { it == ' ' || it == '\t' } }.filter { it.isNotEmpty() }
        return JsonLayout(indents.minByOrNull { it.length } ?: DEFAULT_INDENT, newline)
    }
}

internal data class TextEdit(val start: Int, val end: Int, val replacement: String)

internal class JsonLayout(private val indent: String?, private val newline: String) {

    private val unit = indent.orEmpty()

    private val pretty = indent?.let { step ->
        Json {
            prettyPrint = true
            prettyPrintIndent = step
        }
    }

    fun render(value: JsonElement, depth: Int): String {
        val format = pretty ?: return Json.encodeToString(JsonElement.serializer(), value)
        return format.encodeToString(JsonElement.serializer(), value).replace("\n", newline + unit.repeat(depth))
    }

    fun member(key: String, value: JsonElement, depth: Int): String =
        lineBreak(depth) + JsonPrimitive(key).toString() + (if (pretty == null) ":" else ": ") + render(value, depth)

    fun lineBreak(depth: Int): String = if (indent == null) "" else newline + unit.repeat(depth)
}

private class ObjectPatch(
    private val scanner: JsonTextScanner,
    private val layout: JsonLayout,
    private val edits: MutableList<TextEdit>,
) {

    fun patch(start: Int, old: JsonObject, new: JsonObject, depth: Int) {
        val scanned = scanner.members(start)
        val members = scanned.members
        val kept = members.filter { it.key in new }
        val added = new.filterKeys { it !in old }.map { (key, value) -> layout.member(key, value, depth + 1) }
        if (kept.isEmpty()) {
            val inner = if (added.isEmpty()) "" else added.joinToString(",") + layout.lineBreak(depth)
            if (members.isNotEmpty() || added.isNotEmpty()) edits += TextEdit(start + 1, scanned.close, inner)
            return
        }
        kept.forEach { member -> update(member, old.getValue(member.key), new.getValue(member.key), depth + 1) }
        removeMembers(members, kept)
        if (added.isNotEmpty()) edits += TextEdit(members.last().valueEnd, members.last().valueEnd, added.joinToString("") { ",$it" })
    }

    private fun update(member: JsonMember, old: JsonElement, new: JsonElement, depth: Int) {
        if (old == new) return
        if (old is JsonObject && new is JsonObject) {
            patch(member.valueStart, old, new, depth)
        } else {
            edits += TextEdit(member.valueStart, member.valueEnd, layout.render(new, depth))
        }
    }

    private fun removeMembers(members: List<JsonMember>, kept: List<JsonMember>) {
        val firstKeptIndex = members.indexOf(kept.first())
        if (firstKeptIndex > 0) edits += TextEdit(members.first().keyStart, kept.first().keyStart, "")
        members.zipWithNext().drop(firstKeptIndex).forEach { (previous, member) ->
            if (member !in kept) edits += TextEdit(previous.valueEnd, member.valueEnd, "")
        }
    }
}

internal data class JsonMember(val key: String, val keyStart: Int, val valueStart: Int, val valueEnd: Int)

internal data class JsonMembers(val members: List<JsonMember>, val close: Int)

internal class JsonTextScanner(val text: String) {

    fun skipWhitespace(from: Int): Int {
        var index = from
        while (text[index] in WHITESPACE) index++
        return index
    }

    fun members(start: Int): JsonMembers {
        val members = mutableListOf<JsonMember>()
        var index = skipWhitespace(start + 1)
        while (text[index] != '}') {
            val keyEnd = stringEnd(index)
            val key = Json.parseToJsonElement(text.substring(index, keyEnd)).jsonPrimitive.content
            val valueStart = skipWhitespace(skipWhitespace(keyEnd) + 1)
            val valueEnd = valueEnd(valueStart)
            members += JsonMember(key, index, valueStart, valueEnd)
            index = skipWhitespace(valueEnd)
            if (text[index] == ',') index = skipWhitespace(index + 1)
        }
        return JsonMembers(members, index)
    }

    private fun valueEnd(start: Int): Int = when (text[start]) {
        '"' -> stringEnd(start)
        '{', '[' -> containerEnd(start)
        else -> {
            var index = start
            while (text[index] !in SCALAR_END) index++
            index
        }
    }

    private fun stringEnd(start: Int): Int {
        var index = start + 1
        while (text[index] != '"') index += if (text[index] == '\\') 2 else 1
        return index + 1
    }

    private fun containerEnd(start: Int): Int {
        var depth = 0
        var index = start
        while (true) {
            when (text[index]) {
                '"' -> {
                    index = stringEnd(index)
                    continue
                }
                '{', '[' -> depth++
                '}', ']' -> if (--depth == 0) return index + 1
            }
            index++
        }
    }

    private companion object {
        const val WHITESPACE = " \t\r\n"
        const val SCALAR_END = ",}] \t\r\n"
    }
}

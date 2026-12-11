package dev.taxilane.domain.model

data class ShellSegment(val text: String, val words: List<String>, val wordSpans: List<IntRange>)

object ShellCommandSplitter {

    fun split(command: String): List<ShellSegment> = ShellLexer(command).segments()
}

private val SEPARATORS = setOf(';', '&', '|', '(', ')', '`')
private val DOUBLE_QUOTE_ESCAPES = setOf('"', '\\', '$', '`')
private val ESCAPABLE = SEPARATORS + DOUBLE_QUOTE_ESCAPES + setOf('\'', '<', '>')
private val REDIRECTIONS = listOf("&>>", "&>", ">>", ">|", ">&", "<>", "<&", ">", "<")

private data class Heredoc(val delimiter: String, val stripsTabs: Boolean)

private class ShellLexer(private val input: String, start: Int = 0, private val closer: Char? = null) {
    private val segments = mutableListOf<ShellSegment>()
    private val words = mutableListOf<String>()
    private val wordSpans = mutableListOf<IntRange>()
    private val heredocs = mutableListOf<Heredoc>()
    private var word: StringBuilder? = null
    private var wordStart = start
    private var pendingHeredoc: Boolean? = null
    private var pendingRedirection = false
    private var wordQuoted = false
    private var segmentStart = start
    private var depth = 0
    private var closed = false
    var index = start
        private set

    fun segments(): List<ShellSegment> {
        while (index < input.length && !closed) step(input[index])
        if (!closed) endSegment(input.length, input.length)
        return segments
    }

    private fun step(char: Char) {
        when {
            closes(char) -> endSegment(index, index + 1).also { closed = true }
            pendingRedirection && char == '`' -> nestedWord(index + 1, '`')
            pendingRedirection && input.startsWith("$(", index) && !input.startsWith("$((", index) -> nestedWord(index + 2, ')')
            char == '\'' -> singleQuoted()
            char == '"' -> doubleQuoted()
            char == '\\' -> escaped()
            char == '\n' -> newLine()
            char == '#' && word == null -> skipComment()
            input.startsWith("((", index) || input.startsWith("$((", index) -> arithmetic()
            input.startsWith("$(", index) -> endSegment(index, index + 2).also { depth++ }
            word == null && (input.startsWith("<(", index) || input.startsWith(">(", index)) -> nestedWord(index + 2, ')')
            input.startsWith("<<<", index) -> currentWord().append("<<<").also { index += 3 }
            input.startsWith("<<", index) -> heredocOperator()
            redirectionAt(index) != null -> redirection()
            char in SEPARATORS -> separator(char)
            char.isWhitespace() -> endWord().also { index++ }
            else -> currentWord().append(char).also { index++ }
        }
    }

    private fun closes(char: Char): Boolean = when (val target = closer) {
        null -> false
        '`' -> char == '`'
        else -> char == target && depth == 0
    }

    private fun separator(char: Char) {
        if (char == '(') depth++
        if (char == ')') depth--
        endSegment(index, index + 1)
    }

    private fun redirectionAt(position: Int): String? = REDIRECTIONS.firstOrNull { input.startsWith(it, position) }

    private fun redirection() {
        val operator = REDIRECTIONS.first { input.startsWith(it, index) }
        val descriptor = word?.takeIf { !wordQuoted && it.all(Char::isDigit) }
        if (descriptor != null) word = null else endWord()
        index += operator.length
        pendingRedirection = true
    }

    private fun singleQuoted() {
        val end = input.indexOf('\'', index + 1).takeIf { it >= 0 } ?: input.length
        currentWord().append(input, index + 1, end)
        wordQuoted = true
        index = end + 1
    }

    private fun doubleQuoted() {
        val target = currentWord()
        wordQuoted = true
        index++
        while (index < input.length && input[index] != '"') {
            when {
                input[index] == '`' -> substitution(index + 1, '`')
                input.startsWith("$((", index) -> arithmetic()
                input.startsWith("$(", index) -> substitution(index + 2, ')')
                else -> {
                    val escapes = input[index] == '\\' && index + 1 < input.length && input[index + 1] in DOUBLE_QUOTE_ESCAPES
                    if (escapes) index++
                    target.append(input[index])
                    index++
                }
            }
        }
        index++
    }

    private fun substitution(start: Int, closer: Char) {
        val inner = ShellLexer(input, start, closer)
        segments += inner.segments()
        index = inner.index
    }

    private fun nestedWord(start: Int, closer: Char) {
        val target = currentWord()
        val from = index
        val inner = ShellLexer(input, start, closer)
        segments += inner.segments()
        index = inner.index
        target.append(input, from, index)
    }

    private fun arithmetic() {
        val end = input.indexOf("))", index).takeIf { it >= 0 }?.plus(2) ?: input.length
        currentWord().append(input, index, end)
        index = end
    }

    private fun skipComment() {
        index = input.indexOf('\n', index).takeIf { it >= 0 } ?: input.length
    }

    private fun escaped() {
        val next = input.getOrNull(index + 1)
        when {
            next == null || next == '\n' -> index += 2
            next.isWhitespace() || next in ESCAPABLE -> currentWord().append(next).also { index += 2 }
            else -> currentWord().append('\\').also { index++ }
        }
    }

    private fun newLine() {
        endSegment(index, index + 1)
        skipHeredocBodies()
        segmentStart = index
    }

    private fun heredocOperator() {
        endWord()
        index += 2
        val stripsTabs = input.getOrNull(index) == '-'
        if (stripsTabs) index++
        pendingHeredoc = stripsTabs
    }

    private fun skipHeredocBodies() {
        heredocs.forEach { heredoc ->
            while (index < input.length) {
                val end = input.indexOf('\n', index).takeIf { it >= 0 } ?: input.length
                val line = input.substring(index, end).trimEnd('\r')
                index = end + 1
                if ((if (heredoc.stripsTabs) line.trimStart('\t') else line) == heredoc.delimiter) break
            }
        }
        heredocs.clear()
        index = index.coerceAtMost(input.length)
    }

    private fun currentWord(): StringBuilder = word ?: StringBuilder().also {
        word = it
        wordStart = index
    }

    private fun endWord() {
        val finished = word ?: return
        word = null
        wordQuoted = false
        val stripsTabs = pendingHeredoc
        if (pendingRedirection) {
            pendingRedirection = false
        } else if (stripsTabs == null) {
            words += finished.toString()
            wordSpans += wordStart until index
        } else {
            heredocs += Heredoc(finished.toString(), stripsTabs)
            pendingHeredoc = null
        }
    }

    private fun endSegment(end: Int, next: Int) {
        endWord()
        pendingHeredoc = null
        pendingRedirection = false
        val raw = input.substring(segmentStart, end)
        val textStart = segmentStart + raw.length - raw.trimStart().length
        if (words.isNotEmpty()) segments += ShellSegment(raw.trim(), words.toList(), wordSpans.map { (it.first - textStart) until (it.last + 1 - textStart) })
        words.clear()
        wordSpans.clear()
        index = next
        segmentStart = next
    }
}

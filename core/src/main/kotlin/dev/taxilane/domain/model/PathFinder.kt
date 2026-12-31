package dev.taxilane.domain.model

internal class PathFinder(exactPaths: Collection<String>, folders: Collection<String>) {
    private val exactPaths = KnownPaths(exactPaths)
    private val folders = KnownPaths(folders)

    fun replace(line: String, placeholder: String, transformRest: (String) -> String): String = buildString {
        var from = 0
        ranges(line).forEach { path ->
            append(transformRest(line.substring(from, path.first)))
            append(placeholder)
            from = path.last + 1
        }
        append(transformRest(line.substring(from)))
    }

    fun ranges(line: String): List<IntRange> = buildList {
        var from = 0
        while (true) {
            val start = PATH_START.find(line, from) ?: break
            from = endOfPath(line, start.range)
            add(start.range.first until from)
        }
    }

    private fun endOfPath(line: String, start: IntRange): Int {
        val exact = exactPaths.endAt(line, start.first)
        return endOfQuotedPath(line, start)
            ?: exact?.takeIf { line.indexOfAny(SEPARATORS, it) != it }
            ?: endOfUnknownPath(line, start.first, exact ?: folders.endAt(line, start.first) ?: (start.last + 1))
    }

    private fun endOfUnknownPath(line: String, start: Int, from: Int): Int {
        val limit = limit(line, start, from)
        val certain = endOfWord(line, maxOf(from, line.lastIndexOfAny(SEPARATORS, limit - 1)), limit)
        val doubtful = wordsBeforeSentence(line, certain, limit).lastOrNull { bare(it.value) !in CONNECTIVES }
        return trimmedEnd(line, from, doubtful?.let { it.range.last + 1 } ?: certain)
    }

    private fun wordsBeforeSentence(line: String, from: Int, limit: Int): Sequence<MatchResult> =
        WORD.findAll(line.substring(0, limit), from).takeWhile { bare(it.value) !in SENTENCE_WORDS }

    private fun endOfQuotedPath(line: String, start: IntRange): Int? {
        val quote = line.getOrNull(start.first - 1)?.takeIf { it in QUOTES } ?: return null
        val from = start.last + 1
        val next = NEXT_START.startIn(line, from)
        val closings = (from until (next?.minus(1) ?: line.length)).filter { line[it] == quote && line.getOrNull(it + 1)?.isLetterOrDigit() != true }
        return closings.firstOrNull { quote != APOSTROPHE || !isInsideName(line, it, next ?: line.length) } ?: closings.lastOrNull()
    }

    private fun isInsideName(line: String, apostrophe: Int, limit: Int): Boolean {
        val rest = line.substring(apostrophe + 1, limit).split(REASON_START, 2).first()
        if (rest.startsWith(" ") && bare(rest.trimStart().substringBefore(' ')) in SENTENCE_WORDS) return false
        return rest.any { it in SEPARATORS } || (line[apostrophe - 1] == 's' && APOSTROPHE in rest)
    }

    private fun limit(line: String, start: Int, from: Int): Int =
        listOfNotNull(
            NEXT_START.startIn(line, from),
            REASON_START.startIn(line, from),
            endOfBrackets(line, start, from),
        ).minOrNull() ?: line.length

    private fun endOfWord(line: String, from: Int, limit: Int): Int =
        (from until limit).firstOrNull { line[it].isWhitespace() } ?: limit

    private fun trimmedEnd(line: String, from: Int, end: Int): Int =
        from + line.substring(from, end).trimEnd { it in CLOSING_PUNCTUATION }.length

    private fun bare(word: String): String = word.trim { !it.isLetterOrDigit() }.replace('’', APOSTROPHE)

    private companion object {
        private const val APOSTROPHE = '\''
        private const val QUOTES = "'\"`"
        private const val PATH_START_PATTERN = "(?:~\\w*(?=[\\\\/])|[A-Za-z]:[\\\\/]|/(?=\\S)|\\\\{2,}(?=[^\\s\\\\]))"
        private const val CLOSING_PUNCTUATION = ".,:;)]}'\"`"
        private val SEPARATORS = charArrayOf('/', '\\')
        private val PATH_START = Regex("(?<![\\w:/\\\\.<>~-])$PATH_START_PATTERN|(?<=:)/(?![/\\s])|(?<=file:)//+")
        private val NEXT_START = Regex("(?<![\\p{L}\\p{N}_:/\\\\.<>~)\\]}-])$PATH_START_PATTERN|\\b[A-Za-z][\\w+.-]*://")
        private val REASON_START = Regex(
            "[:;](?=\\s|$)|\\((?=No such file|Permission denied|Operation not permitted|Is a directory|Not a directory|Access is denied|The (?:system|process) cannot)",
        )
        private val WORD = Regex("\\S+")
        private val SENTENCE_WORDS = setOf(
            "is", "isn't", "are", "aren't", "was", "wasn't", "were", "weren't", "has", "hasn't", "have", "haven't", "had",
            "does", "doesn't", "did", "didn't", "can", "can't", "cannot", "could", "couldn't", "will", "won't", "must", "needs", "no", "not", "only",
            "while", "because", "but", "which", "that", "so", "also", "already", "failed", "exists", "points",
        )
        private val CONNECTIVES = setOf(
            "", "a", "an", "the", "and", "or", "of", "to", "in", "on", "at", "for", "from", "with", "by", "as", "into", "after", "before", "when", "if",
        )
    }
}

private fun Regex.startIn(line: String, from: Int): Int? = find(line, from)?.let { it.range.first }

private fun endOfBrackets(line: String, start: Int, from: Int): Int? {
    val open = line.substring(0, start).fold(0) { open, char -> maxOf(0, open + depthChange(char)) }
    if (open == 0) return null
    var depth = 1
    return (from until line.length).firstOrNull { index ->
        depth += depthChange(line[index])
        depth == 0
    }
}

private fun depthChange(char: Char): Int = when (char) {
    '(' -> 1
    ')' -> -1
    else -> 0
}

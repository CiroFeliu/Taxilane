package dev.taxilane.architecture

object DiscardedFailures {

    private const val USECASE_SOURCES = "$DOMAIN_SOURCES/usecase/"
    private const val CATCHER = "runSuspendCatching"
    private val call = Regex("""(?<![\w@.])$CATCHER\s*(?=[({])""")
    private val consumers = listOf(".", "?.", "?:", "!!", "else")
    private val lambdaParameters = Regex("""[\w\s,():<>?*]*""")
    private val labelledReturn = Regex("""\breturn(@\w+)?\z""")
    private val valueTokens = setOf('=', '(', ',', ':', '+', '-', '*', '/', '&', '|', '<', '!', '[')
    private val blockWithoutValue = Regex(
        """(\bfun\b.*[)\w>?]|^\s*\).*|\b(if|for|while|catch)\s*\(.*\)|\b(else|try|finally|do|forEach|forEachIndexed|onEach|also|apply|onSuccess|onFailure)|\brepeat\s*\(.*\))\s*$""",
    )

    fun discards(source: KotlinSource): List<Int> {
        val code = source.scanned.code.joinToString("\n")
        return call.findAll(code)
            .filter { isDiscarded(code, it.range.first, endOfCall(code, it.range.last + 1)) }
            .map { match -> code.substring(0, match.range.first).count { it == '\n' } + 1 }
            .toList()
    }

    private fun endOfCall(code: String, start: Int): Int {
        var end = start
        if (code[end] == '(') end = closing(code, end) + 1
        val lambda = end + code.substring(end).takeWhile { it == ' ' }.length
        return if (code.getOrNull(lambda) == '{') closing(code, lambda) + 1 else end
    }

    private fun closing(code: String, open: Int): Int {
        var depth = 0
        for (index in open until code.length) {
            when (code[index]) {
                '(', '{', '[' -> depth++
                ')', '}', ']' -> if (--depth == 0) return index
            }
        }
        return code.length - 1
    }

    private fun isDiscarded(code: String, start: Int, end: Int): Boolean {
        val after = code.substring(end).trimStart()
        val before = code.substring(0, start).trimEnd()
        val opening = enclosingBrace(before)
        if (opening == null || consumers.any(after::startsWith) || isOperand(code.substring(0, start), opening)) return false
        return !after.startsWith("}") || blockWithoutValue.containsMatchIn(before.substring(0, opening).substringAfterLast('\n'))
    }

    private fun isOperand(preceding: String, opening: Int): Boolean {
        val before = preceding.trimEnd()
        return when {
            before.endsWith("->") -> !lambdaParameters.matches(before.substring(opening + 1).removeSuffix("->"))
            else -> labelledReturn.containsMatchIn(preceding.trimEnd(' ')) || before.last() in valueTokens || before.endsWith("else")
        }
    }

    private fun enclosingBrace(before: String): Int? {
        var depth = 0
        for (index in before.indices.reversed()) {
            when (before[index]) {
                '}' -> depth++
                '{' -> if (depth-- == 0) return index
            }
        }
        return null
    }

    fun violations(tree: SourceTree, exceptions: Map<String, Int>): List<String> {
        val found = tree.production("core").filter { it.path.startsWith(USECASE_SOURCES) }
            .associateWith(::discards)
            .filterValues { it.isNotEmpty() }
        val unlisted = found.filterKeys { it.path !in exceptions }.flatMap { (source, lines) ->
            lines.map { "${source.location(it)}: discards the result of $CATCHER; handle its failure" }
        }
        val counts = found.entries.associate { (source, lines) -> source.path to lines.size }
        val listed = exceptions.mapNotNull { (path, listed) ->
            val count = counts[path] ?: 0
            when {
                count == 0 -> "$path: no longer discards a failure, remove it from the discarded failure exceptions"
                count > listed -> "$path: discards $count failures, over its listed $listed"
                count < listed -> "$path: discards $count failures, lower its entry from $listed to $count"
                else -> null
            }
        }
        return unlisted + listed
    }
}

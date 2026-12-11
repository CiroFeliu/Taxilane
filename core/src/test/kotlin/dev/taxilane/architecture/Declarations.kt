package dev.taxilane.architecture

data class Parameter(val name: String, val type: String, val hasDefault: Boolean, val line: Int)

data class ClassDeclaration(
    val source: KotlinSource,
    val name: String,
    val line: Int,
    val isTopLevel: Boolean,
    val isSealed: Boolean,
    val parameters: List<Parameter>,
    val supertypes: List<String>,
)

object Declarations {

    private val header = Regex("""^([ \t]*)((?:@[\w.]+(?:\([^)]*\))?\s+)*(?:(?:public|internal|private|protected|data|sealed|abstract|open|value|inner)\s+)*)class\s+(\w+)""", RegexOption.MULTILINE)
    private val constructorPrefix = Regex("""^\s*(?:<[^>]*>)?\s*(?:(?:public|internal|private|protected)\s+)?(?:@\w+\s+)*(?:constructor\s*)?\(""")
    private val modifiers = Regex("""^(?:(?:@\w+(?:\([^)]*\))?|private|internal|protected|public|override|val|var|vararg|crossinline|noinline)\s+)*""")
    private val supertypeName = Regex("""^\s*([A-Z]\w*(?:\.\w+)*)""")

    fun classes(source: KotlinSource): List<ClassDeclaration> {
        val code = source.scanned.code.joinToString("\n")
        return header.findAll(code).map { match ->
            val nameEnd = match.range.last + 1
            val open = constructorPrefix.find(code.substring(nameEnd))?.let { nameEnd + it.range.last }
            val close = open?.let { closingParenthesis(code, it) }
            val parameters = if (open != null && close != null) parameters(code, open + 1, close) else emptyList()
            ClassDeclaration(
                source = source,
                name = match.groupValues[3],
                line = lineAt(code, match.range.first + match.groupValues[1].length),
                isTopLevel = match.groupValues[1].isEmpty(),
                isSealed = "sealed" in match.groupValues[2].split(Regex("\\s+")),
                parameters = parameters,
                supertypes = supertypes(code, (close ?: (nameEnd - 1)) + 1),
            )
        }.toList()
    }

    fun lineAt(code: String, index: Int): Int = code.substring(0, index).count { it == '\n' } + 1

    private fun closingParenthesis(code: String, open: Int): Int? {
        var depth = 0
        for (index in open until code.length) {
            when (code[index]) {
                '(' -> depth++
                ')' -> if (--depth == 0) return index
            }
        }
        return null
    }

    private fun parameters(code: String, start: Int, end: Int): List<Parameter> =
        parameterRanges(code, start, end).mapNotNull { (from, to) ->
            val text = code.substring(from, to)
            val trimmed = text.trimStart()
            if (trimmed.isBlank()) return@mapNotNull null
            val offset = from + (text.length - trimmed.length)
            val declaration = trimmed.removePrefix(modifiers.find(trimmed)?.value.orEmpty())
            val colon = topLevelIndex(declaration, ':') ?: return@mapNotNull null
            val equals = topLevelIndex(declaration, '=')
            Parameter(
                name = declaration.substring(0, colon).trim(),
                type = declaration.substring(colon + 1, equals ?: declaration.length).trim(),
                hasDefault = equals != null,
                line = lineAt(code, offset),
            )
        }

    private fun parameterRanges(code: String, start: Int, end: Int): List<Pair<Int, Int>> {
        val parts = mutableListOf<Pair<Int, Int>>()
        var depth = 0
        var inDefault = false
        var from = start
        for (index in start until end) {
            when {
                code[index] == ',' && depth == 0 -> {
                    parts += from to index
                    from = index + 1
                    inDefault = false
                }
                depth == 0 && isAssignment(code, index) -> inDefault = true
                else -> depth += depthChange(code, index, angles = !inDefault)
            }
        }
        parts += from to end
        return parts
    }

    private fun isAssignment(text: String, index: Int): Boolean =
        text[index] == '=' && text.getOrNull(index + 1) !in setOf('=', '>') && text.getOrNull(index - 1) !in setOf('!', '<', '>', '=')

    private fun topLevelSplit(code: String, start: Int, end: Int, separator: Char): List<Pair<Int, Int>> {
        val parts = mutableListOf<Pair<Int, Int>>()
        var depth = 0
        var from = start
        for (index in start until end) {
            val char = code[index]
            depth += depthChange(code, index)
            if (char == separator && depth == 0) {
                parts += from to index
                from = index + 1
            }
        }
        parts += from to end
        return parts
    }

    private fun topLevelIndex(text: String, target: Char): Int? {
        var depth = 0
        text.indices.forEach { index ->
            val isArrowOrComparison = target == '=' && (text.getOrNull(index + 1) == '=' || text.getOrNull(index - 1) in setOf('!', '<', '>', '='))
            if (text[index] == target && depth == 0 && !isArrowOrComparison) return index
            depth += depthChange(text, index)
        }
        return null
    }

    private fun depthChange(text: String, index: Int, angles: Boolean = true): Int = when (text[index]) {
        '(', '[', '{' -> 1
        ')', ']', '}' -> -1
        '<' -> if (angles) 1 else 0
        '>' -> if (angles && text.getOrNull(index - 1) != '-') -1 else 0
        else -> 0
    }

    private fun withoutTypeParameters(text: String): String {
        if (!text.startsWith("<")) return text
        var depth = 0
        val end = text.indices.firstOrNull { index ->
            depth += depthChange(text, index)
            depth == 0
        }
        return end?.let { text.substring(it + 1) } ?: text
    }

    private fun supertypes(code: String, from: Int): List<String> {
        val rest = code.substring(from.coerceAtMost(code.length))
        val afterSpaces = withoutTypeParameters(rest.trimStart(' ', '\t')).trimStart(' ', '\t')
        if (!afterSpaces.startsWith(":")) return emptyList()
        val list = afterSpaces.substring(1).substringBefore('{').substringBefore("\n\n").substringBefore("\n)")
        val starts = topLevelSplit(list, 0, list.length, ',')
        return starts.mapNotNull { (start, end) -> supertypeName.find(list.substring(start, end))?.groupValues?.get(1) }
    }
}

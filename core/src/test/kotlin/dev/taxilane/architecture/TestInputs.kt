package dev.taxilane.architecture

object TestInputs {

    private const val CALL = """\b(?:Path\.of|Paths\.get|Path|File)\("""
    private const val WORKING_DIRECTORY = """"user\.dir""""
    private const val FIXTURES = "testFixtures"
    private const val PATTERN_CALL = "include("
    private val opensRelativePath = Regex("""$CALL\s*"(?![/$])|$WORKING_DIRECTORY""")
    private val parentOfWorkingDirectory = Regex("""$CALL(?:"\.?")?\)(?:\s*\.\w+(?:\(\))?)*?\s*\.parent(?:File)?\b""")
    private val folderAbove = Regex("""(?:$CALL\s*|\bresolve\()"\.\.["/]|$WORKING_DIRECTORY""")
    private val callInPieces = Regex("""$CALL\s*("[^"$]*"(?:\s*,\s*"[^"$]*")+)""")
    private val piece = Regex(""""([^"]*)"""")
    private val relativePath = Regex("""[\w.@-]+(?:/[\w.@-]+)*""")

    fun violations(tree: SourceTree, isFile: (String) -> Boolean): List<String> = tree.kotlinSources
        .filter { !it.isProduction && opensRelativePath.containsMatchIn(it.text) }
        .flatMap { source -> undeclared(source, inputsOf(source, tree), isFile) }

    private fun undeclared(source: KotlinSource, inputs: List<Regex>, isFile: (String) -> Boolean): List<String> =
        (source.scanned.literals + pathsInPieces(source))
            .flatMap { literal -> candidates(source, literal.text).filter(isFile).map { literal.line to it } }
            .distinct()
            .filter { (_, file) -> inputs.none { it.matches(file) } }
            .map { (line, file) -> "${source.location(line)}: reads $file${problem(source)}" }

    private fun problem(source: KotlinSource): String = if (source.sourceSet == FIXTURES) {
        " from a shared fixture, which runs in the tasks of other modules; open it in the test that needs it and pass it to the fixture"
    } else {
        ", which isn't an input of the ${source.sourceSet} task in ${source.module}/build.gradle.kts; " +
            "add it with its whole path from the repository's root, or a cached result hides the change"
    }

    private fun candidates(source: KotlinSource, path: String): List<String> = when {
        !relativePath.matches(path) -> emptyList()
        path.startsWith("../") -> listOf(path.removePrefix("../"))
        parentOfWorkingDirectory.containsMatchIn(source.text) || folderAbove.containsMatchIn(source.text) -> listOf("${source.module}/$path", path)
        else -> listOf("${source.module}/$path")
    }

    private fun pathsInPieces(source: KotlinSource): List<SourceLiteral> = callInPieces.findAll(source.text).map { call ->
        val line = source.text.take(call.range.first).count { it == '\n' } + 1
        SourceLiteral(line, piece.findAll(call.groupValues[1]).joinToString("/") { it.groupValues[1] })
    }.toList()

    private fun inputsOf(source: KotlinSource, tree: SourceTree): List<Regex> {
        val script = tree.gradleScripts.find { it.path == "${source.module}/build.gradle.kts" } ?: return emptyList()
        val task = Regex.escape(source.sourceSet)
        val opening = Regex("""(?:val \w+ = )?tasks\.(?:$task|(?:named|register)<Test>\("$task"\)) \{""")
        val lines = script.text.lines()
        val blocks = lines.indices.filter { opening.matches(lines[it]) }.map { start ->
            start + 1..(start until lines.size).first { it == lines.lastIndex || lines[it] == "}" } + 1
        }
        return script.scanned.literals.filter { literal -> blocks.any { literal.line in it } }.map { literal ->
            if (PATTERN_CALL in lines[literal.line - 1]) glob(literal.text) else fileOrFolder(literal.text)
        }
    }

    private fun fileOrFolder(path: String): Regex = Regex("${Regex.escape(path)}(?:/.*)?")

    private fun glob(pattern: String): Regex = Regex(
        pattern.split("**/").joinToString("(?:.*/)?") { nested ->
            nested.split("**").joinToString(".*") { part -> part.split("*").joinToString("[^/]*", transform = Regex::escape) }
        },
    )
}

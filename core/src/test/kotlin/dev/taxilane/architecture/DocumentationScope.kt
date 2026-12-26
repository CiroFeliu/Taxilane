package dev.taxilane.architecture

class DocumentationScope private constructor(private val readByTests: Set<String>, documentation: List<String>) {

    private val globs = documentation.map(::glob)
    private val folders = documentation.filter { it.endsWith(FOLDER_CONTENT) }.map { it.removeSuffix(FOLDER_CONTENT) }

    fun violations(tree: SourceTree, isFile: (String) -> Boolean): List<String> {
        val reads = tree.kotlinSources
            .filter { !it.isProduction && readsTheRepository.containsMatchIn(it.text) }
            .flatMap { source -> source.scanned.literals.map { DocumentationRead(source, it) } }
            .filter { isDocumentation(it.page) }
        val leftover = (readByTests - reads.map { it.page }.toSet())
            .map { "$SCRIPT: runs the suite for $it, but no test that reads the repository names it; remove it only if none reads it" }
        return reads.mapNotNull { problem(it, tree, isFile) } + leftover
    }

    private fun problem(read: DocumentationRead, tree: SourceTree, isFile: (String) -> Boolean): String? = when {
        !isFile(read.page) -> "${read.location}: \"${read.page}\" isn't a documentation file; name each page a test reads with its whole path from the repository's root"
        read.page !in readByTests -> "${read.location}: reads ${read.page}, which $SCRIPT counts as documentation no test reads; add it to the pages that run the suite"
        !read.isInputOfItsModule(tree) -> "${read.location}: reads ${read.page}, which isn't an input of the test task in ${read.gradleScript}; add it, or a cached result hides the change"
        else -> null
    }

    private fun isDocumentation(path: String): Boolean = path.trimEnd('/') in folders || globs.any { it.matches(path) }

    private class DocumentationRead(source: KotlinSource, literal: SourceLiteral) {

        val page = literal.text.removePrefix("../")
        val location = source.location(literal.line)
        val gradleScript = "${source.module}/build.gradle.kts"

        fun isInputOfItsModule(tree: SourceTree): Boolean =
            tree.gradleScripts.any { script -> script.path == gradleScript && script.scanned.literals.any { it.text == page } }
    }

    companion object {
        const val SCRIPT = ".github/tests/docs-only.sh"
        private const val ANYTHING_ELSE = "*"
        private const val FOLDER_CONTENT = "/*"
        private val readsTheRepository = Regex("""\b(?:Path\.of|Paths\.get|Path|File)\("(?:\.\.?(?:/[^"]*)?)?"|"user\.dir"""")
        private val branch = Regex("""^\s+(\S.*)\)$""")

        fun of(script: String): DocumentationScope {
            val branches = script.lines().mapNotNull { branch.find(it)?.groupValues?.get(1)?.split(" | ") }
            require(branches.size == 3 && branches.last() == listOf(ANYTHING_ELSE)) {
                "Expected $SCRIPT to list the pages tests read, the documentation and anything else, found $branches"
            }
            return DocumentationScope(branches[0].toSet(), branches[1])
        }

        private fun glob(pattern: String): Regex = Regex(pattern.split("*").joinToString(".*", transform = Regex::escape))
    }
}

package dev.taxilane.domain.model

class Redactor(
    private val home: String,
    private val userName: String,
    private val projectNames: () -> Collection<String>,
    private val branchNames: () -> Collection<String>,
    private val folders: () -> Collection<String>,
) {
    fun redact(text: String, knownPaths: Collection<String> = emptyList()): String {
        val paths = PathFinder(withShownForms(knownPaths), withShownForms(folders() + home))
        return text.lineSequence().joinToString("\n") { line ->
            if (STACK_FRAME.containsMatchIn(line) && HIDDEN_PLACEHOLDER !in line) line else paths.replace(line, PATH_PLACEHOLDER, ::redactNames)
        }
    }

    private fun withShownForms(paths: Collection<String>): List<String> = paths.flatMap { listOf(it, printable(it)) }

    private fun redactNames(text: String): String {
        var result = text
        branchNames().filter { it.isNotBlank() }.sortedByDescending { it.length }.forEach { branch ->
            result = result.replace(branch, BRANCH)
        }
        projectNames().filter(::isDistinctiveName).sortedByDescending { it.length }.forEach { name ->
            result = result.replace(wholeWord(name), PROJECT)
        }
        if (home.length > 1) result = result.replace(home, USER)
        if (userName.length >= MIN_NAME_LENGTH) result = result.replace(wholeWord(userName), USER)
        return result
    }

    private fun isDistinctiveName(name: String): Boolean =
        name.length >= MIN_NAME_LENGTH && name.lowercase() !in COMMON_NAMES

    private fun wholeWord(name: String): Regex = Regex("(?<![\\w-])${Regex.escape(name)}(?![\\w-])")

    companion object {
        const val PATH_PLACEHOLDER = "<path>"
        const val HIDDEN_PLACEHOLDER = "<hidden>"
        private const val BRANCH = "<branch>"
        private const val PROJECT = "<project>"
        private const val USER = "<user>"
        private const val MIN_NAME_LENGTH = 3
        private val STACK_FRAME = Regex("^\\s*(at [\\w$][^\\s(:\\\\]*\\(|\\.\\.\\. \\d+ (more|common))")
        private val COMMON_NAMES = setOf(
            "app", "apps", "src", "main", "test", "tests", "core", "lib", "api", "web", "ios", "android",
            "build", "docs", "data", "common", "shared", "client", "server", "project", "repo", "demo",
        )
    }
}

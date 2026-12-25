package dev.taxilane.domain.model

private const val TESTS_OPTION = "--tests"
private val readingOptions = setOf("--stop", "--status", "--version", "-v", "--help", "-h", "--dry-run", "-m")
private val readingTasks = setOf(
    "help", "tasks", "projects", "properties", "dependencies", "dependencyInsight", "buildEnvironment", "javaToolchains",
    "outgoingVariants", "resolvableConfigurations",
)
private val continuousOptions = setOf("--continuous", "-t")
private val fullOptions = setOf("--rerun-tasks", "--refresh-dependencies", "-U")
private val compiledLanguages = listOf("Kotlin", "Java", "Groovy", "Scala")
private val linkedOutputs = listOf("Executable", "Library")
private val jvmTestTasks = setOf("test", "jvmTest", "desktopTest")
private val valueOptions = setOf(
    "-p", "--project-dir", "--args", "--console", "-x", "--exclude-task", "-c", "--settings-file",
    "-b", "--build-file", "-g", "--gradle-user-home", "-I", "--init-script", TESTS_OPTION, "--task",
    "--configuration", "--dependency", "--property", "--group", "--variant", "--max-workers", "--warning-mode",
    "-P", "--project-prop", "-D", "--system-prop",
)

internal class GradleInvocation(private val arguments: List<String>) {

    private val words = arguments.withoutValuesOf(valueOptions)
    private val tasks = words.filter(::isTask)

    val onlyReads: Boolean
        get() = words.any { it in readingOptions } || tasks.isNotEmpty() && tasks.all { taskName(it) in readingTasks }

    val keepsRunning: Boolean
        get() = words.any { it in continuousOptions } || tasks.isNotEmpty() && tasks.all { isLongRunning(taskName(it)) }

    val isSmall: Boolean
        get() = onlyReads || words.none { it in fullOptions || it in continuousOptions } && namesOneModule() && taskGroups().all(::isNarrow)

    private fun namesOneModule(): Boolean =
        tasks.map { it.removePrefix(":").substringBeforeLast(':', "") }.distinct().singleOrNull().orEmpty().isNotEmpty()

    private fun taskGroups(): List<List<String>> {
        val starts = arguments.indices.filter { isTask(arguments[it]) && arguments.getOrNull(it - 1) !in valueOptions }
        return starts.zip(starts.drop(1) + arguments.size) { start, end -> arguments.subList(start, end) }
    }

    private fun isNarrow(group: List<String>): Boolean {
        val name = taskName(group.first())
        return isCompile(name) || isTest(name) && group.any { it == TESTS_OPTION || it.startsWith("$TESTS_OPTION=") }
    }

    private fun isCompile(name: String): Boolean =
        name.endsWith("classes", ignoreCase = true) || name.startsWith("compile") && isLanguageCompile(name)

    private fun isLanguageCompile(name: String): Boolean =
        compiledLanguages.any { it in name } && linkedOutputs.none { it in name }

    private fun isTest(name: String): Boolean = name in jvmTestTasks || name.startsWith("test") && name.endsWith("UnitTest")

    private fun isLongRunning(name: String): Boolean = name == "run" || name.endsWith("Run")

    private fun taskName(task: String): String = task.substringAfterLast(':')

    private fun isTask(word: String): Boolean = !word.startsWith("-") && !isProcessSubstitution(word)
}

internal fun List<String>.withoutValuesOf(options: Set<String>): List<String> =
    filterIndexed { index, _ -> getOrNull(index - 1) !in options }

internal fun isProcessSubstitution(word: String): Boolean = word.startsWith("<(") || word.startsWith(">(")

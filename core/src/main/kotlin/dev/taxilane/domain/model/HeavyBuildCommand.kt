package dev.taxilane.domain.model

data class UnwrappedBuild(val assignments: List<String>, val command: String)

object HeavyBuildCommand {

    private val assignment = Regex("^[A-Za-z_][A-Za-z0-9_]*=.*")
    private val leadingBlanks = Regex("^(\\s|\\\\\n)+")
    private val launchers = setOf("env", "time", "nice", "nohup", "command", "exec")
    private val keywords = setOf("{", "!", "if", "elif", "then", "else", "do", "while", "until")
    private val windowsSuffixes = listOf(".exe", ".cmd", ".bat")
    private val gradleExecutables = setOf("gradle", "gradlew")
    private val mavenExecutables = setOf("mvn", "mvnw")
    private val gradleLightOptions = setOf("--stop", "--status", "--version", "-v")
    private val gradleLightTasks = setOf("help", "tasks")
    private val gradleContinuousOptions = setOf("--continuous", "-t")
    private val gradleValueOptions = setOf(
        "-p", "--project-dir", "--args", "--console", "-x", "--exclude-task", "-c", "--settings-file",
        "-b", "--build-file", "-g", "--gradle-user-home", "-I", "--init-script", "--tests", "--task",
    )
    private val mavenLightOptions = setOf("--version", "-v")
    private val xcodebuildLightOptions = setOf("-version", "-list", "-showsdks", "-showdestinations", "-showBuildSettings")
    private val swiftBuildCommands = setOf("build", "test")

    fun unwrappedBuilds(command: String): List<UnwrappedBuild> =
        ShellCommandSplitter.split(command).filter { isUnwrappedBuild(it.words) }.map(::unwrapped)

    private fun unwrapped(segment: ShellSegment): UnwrappedBuild {
        val words = segment.words
        val start = words.indexOfFirst { it !in keywords && !assignment.matches(it) }
        val assignments = (0 until start).filter { words[it] !in keywords }.map { segment.text.substring(segment.wordSpans[it]) }
        val commandStart = if (start == 0) 0 else segment.wordSpans[start - 1].last + 1
        return UnwrappedBuild(assignments, segment.text.substring(commandStart).replace(leadingBlanks, ""))
    }

    private fun isUnwrappedBuild(words: List<String>): Boolean {
        val start = words.indexOfFirst { !assignment.matches(it) && executableName(it) !in launchers && it !in keywords }
        if (start < 0) return false
        val arguments = words.drop(start + 1)
        return when (executableName(words[start])) {
            in gradleExecutables -> !isLightGradle(arguments)
            in mavenExecutables -> arguments.none { it in mavenLightOptions }
            "xcodebuild" -> arguments.none { it in xcodebuildLightOptions }
            "swift" -> arguments.firstOrNull { !it.startsWith("-") } in swiftBuildCommands
            else -> false
        }
    }

    private fun isLightGradle(arguments: List<String>): Boolean {
        if (arguments.any { it in gradleLightOptions || it in gradleContinuousOptions }) return true
        val tasks = gradleTasks(arguments)
        return tasks.isNotEmpty() && (tasks.all { it in gradleLightTasks } || tasks.all(::isLongRunningTask))
    }

    private fun gradleTasks(arguments: List<String>): List<String> =
        arguments.filterIndexed { index, argument ->
            !argument.startsWith("-") && !isProcessSubstitution(argument) && arguments.getOrNull(index - 1) !in gradleValueOptions
        }

    private fun isProcessSubstitution(argument: String): Boolean = argument.startsWith("<(") || argument.startsWith(">(")

    private fun isLongRunningTask(task: String): Boolean {
        val name = task.substringAfterLast(':')
        return name == "run" || name.endsWith("Run")
    }

    private fun executableName(word: String): String {
        val name = word.substringAfterLast('/').substringAfterLast('\\').lowercase()
        val suffix = windowsSuffixes.firstOrNull { name.endsWith(it) }
        return if (suffix == null) name else name.removeSuffix(suffix)
    }
}

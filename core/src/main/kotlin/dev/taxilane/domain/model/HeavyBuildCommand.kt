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
    private val mavenReadingOptions = setOf("--version", "-v", "--help", "-h")
    private val mavenValueOptions = setOf(
        "-pl", "--projects", "-P", "--activate-profiles", "-f", "--file", "-s", "--settings", "-gs", "--global-settings",
        "-t", "--toolchains", "-T", "--threads", "-l", "--log-file", "-rf", "--resume-from", "-D", "--define",
    )
    private val xcodebuildReadingOptions = setOf(
        "-version", "-list", "-showsdks", "-showdestinations", "-showBuildSettings", "-showTestPlans", "-help", "-usage",
    )
    private val swiftBuildCommands = setOf("build", "test")

    fun unwrappedBuilds(command: String): List<UnwrappedBuild> =
        ShellCommandSplitter.split(command).filter { isUnwrappedBuild(it.words) }.map(::unwrapped)

    fun sizeOf(words: List<String>): BuildSize {
        val invocation = invocationOf(words) ?: return BuildSize.FULL
        val isSmall = when (invocation.tool) {
            BuildTool.GRADLE -> GradleInvocation(invocation.arguments).isSmall
            else -> onlyReads(invocation)
        }
        return if (isSmall) BuildSize.SMALL else BuildSize.FULL
    }

    private fun unwrapped(segment: ShellSegment): UnwrappedBuild {
        val words = segment.words
        val start = words.indexOfFirst { it !in keywords && !assignment.matches(it) }
        val assignments = (0 until start).filter { words[it] !in keywords }.map { segment.text.substring(segment.wordSpans[it]) }
        val commandStart = if (start == 0) 0 else segment.wordSpans[start - 1].last + 1
        return UnwrappedBuild(assignments, segment.text.substring(commandStart).replace(leadingBlanks, ""))
    }

    private fun isUnwrappedBuild(words: List<String>): Boolean {
        val invocation = invocationOf(words) ?: return false
        return !onlyReads(invocation) && !keepsRunning(invocation)
    }

    private fun invocationOf(words: List<String>): BuildInvocation? {
        val start = words.indexOfFirst { !assignment.matches(it) && executableName(it) !in launchers && it !in keywords }
        if (start < 0) return null
        val arguments = words.drop(start + 1)
        val tool = when (executableName(words[start])) {
            in gradleExecutables -> BuildTool.GRADLE
            in mavenExecutables -> BuildTool.MAVEN
            "xcodebuild" -> BuildTool.XCODEBUILD
            "swift" -> BuildTool.SWIFT.takeIf { swiftCommand(arguments) in swiftBuildCommands }
            else -> null
        }
        return tool?.let { BuildInvocation(it, arguments) }
    }

    private fun onlyReads(invocation: BuildInvocation): Boolean = when (invocation.tool) {
        BuildTool.GRADLE -> GradleInvocation(invocation.arguments).onlyReads
        BuildTool.MAVEN -> onlyReadsMaven(invocation.arguments)
        BuildTool.XCODEBUILD -> invocation.arguments.any { it in xcodebuildReadingOptions }
        BuildTool.SWIFT -> swiftCommand(invocation.arguments) == "build" && "--show-bin-path" in invocation.arguments
    }

    private fun keepsRunning(invocation: BuildInvocation): Boolean =
        invocation.tool == BuildTool.GRADLE && GradleInvocation(invocation.arguments).keepsRunning

    private fun onlyReadsMaven(arguments: List<String>): Boolean {
        val words = arguments.withoutValuesOf(mavenValueOptions)
        val goals = words.filterNot { it.startsWith("-") || isProcessSubstitution(it) }
        return words.any { it in mavenReadingOptions } || goals.isNotEmpty() && goals.all { it.startsWith("help:") || it == "dependency:tree" }
    }

    private fun swiftCommand(arguments: List<String>): String? = arguments.firstOrNull { !it.startsWith("-") }

    private fun executableName(word: String): String {
        val name = word.substringAfterLast('/').substringAfterLast('\\').lowercase()
        val suffix = windowsSuffixes.firstOrNull { name.endsWith(it) }
        return if (suffix == null) name else name.removeSuffix(suffix)
    }

    private enum class BuildTool { GRADLE, MAVEN, XCODEBUILD, SWIFT }

    private class BuildInvocation(val tool: BuildTool, val arguments: List<String>)
}

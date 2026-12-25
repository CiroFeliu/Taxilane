package dev.taxilane.cli

import dev.taxilane.domain.usecase.PrepareHotMcpLaunchUseCase

data class McpHotReloadCommand(val module: String? = null) : CliCommand

internal fun parseMcp(rest: List<String>): McpHotReloadCommand {
    mcpUsageProblem(rest)?.let { throw UsageException(it) }
    return McpHotReloadCommand(rest.getOrNull(1))
}

private fun mcpUsageProblem(rest: List<String>): String? {
    val server = rest.firstOrNull()
    val arguments = rest.drop(1)
    val option = arguments.firstOrNull { it.startsWith("-") }
    return when {
        server == null -> "'mcp' needs a server: hot-reload"
        server != HOT_RELOAD -> "unknown MCP server '$server' for 'mcp'; the only one is $HOT_RELOAD"
        option != null -> "unknown option '$option' for 'mcp $HOT_RELOAD'"
        arguments.size > 1 -> "'mcp $HOT_RELOAD' takes a single module, got '${arguments.joinToString(" ")}'"
        else -> null
    }
}

internal class McpCommands(
    private val prepare: PrepareHotMcpLaunchUseCase,
    private val workingDirectory: String,
    private val out: (String) -> Unit,
    private val worktreeTopLevel: suspend (String) -> String,
) {
    suspend fun run(command: McpHotReloadCommand): Int {
        val launch = prepare(worktreeTopLevel(workingDirectory), command.module).getOrThrow()
        out(launch.javaExecutable)
        out(launch.argumentFile)
        return EXIT_OK
    }

    private companion object {
        const val EXIT_OK = 0
    }
}

private const val HOT_RELOAD = "hot-reload"

internal val MCP_HELP = """
  mcp hot-reload [<module>]   Prepare the worktree's Compose Hot Reload MCP server to run as a plain Java process,
                              with no Gradle daemon behind it, and print the Java executable and the argument file
                              to run it with (java @<file>); the module defaults to the desktop-app provider's;
                              the launch is read through Gradle once and again when the build files or logic change;
                              exits non-zero with nothing printed when it can't be prepared
""".trimIndent()

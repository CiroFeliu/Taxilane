package dev.taxilane.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class HotMcpLaunch(
    val javaExecutable: String,
    val classpath: List<String>,
    val mainClass: String,
    val jvmArguments: List<String>,
    val buildFiles: List<String>,
    val buildLogicFolders: List<String>,
)

@Serializable
data class KeptHotMcpLaunch(val fingerprint: String, val launch: HotMcpLaunch)

data class PreparedHotMcpLaunch(val javaExecutable: String, val argumentFile: String)

class HotMcpLaunchFailure(val problem: HotMcpLaunchProblem) : WorktreeError(problem.message)

sealed interface HotMcpLaunchProblem {
    val message: String

    data object ModuleRequired : HotMcpLaunchProblem {
        override val message: String =
            "No module to prepare the Hot Reload MCP server for. Pass one, as in `taxilane mcp hot-reload :desktopApp`, " +
                "or declare \"providers\": { \"desktop-app\": { \"module\": \":desktopApp\" } } in .taxilane.json."
    }

    data class GradleFailed(val module: String, val detail: String) : HotMcpLaunchProblem {
        override val message: String = "Gradle couldn't read the Hot Reload MCP server of $module: $detail"
    }

    data class Unreadable(val module: String, val detail: String) : HotMcpLaunchProblem {
        override val message: String = "The launch Gradle wrote for the Hot Reload MCP server of $module can't be read: $detail"
    }
}

fun hotMcpArgumentFile(launch: HotMcpLaunch, pathSeparator: String): String =
    (launch.jvmArguments + listOf("-cp", launch.classpath.joinToString(pathSeparator), launch.mainClass))
        .joinToString("\n", postfix = "\n") { quotedForArgumentFile(it) }

fun quotedForArgumentFile(argument: String): String =
    "\"" + argument.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

fun hotMcpLaunchDirectory(worktreePath: String, module: String): String =
    "${worktreePath.trimEnd('/')}/build/taxilane/hot-mcp/${module.trim(':').replace(':', '-')}"

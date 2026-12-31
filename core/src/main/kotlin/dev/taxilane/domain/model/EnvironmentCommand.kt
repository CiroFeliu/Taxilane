package dev.taxilane.domain.model

object EnvironmentCommand {

    fun posix(variables: List<Pair<String, String>>, command: String): String =
        if (variables.isEmpty()) command else "env " + variables.joinToString(" ") { (name, value) -> ShellQuoting.posix("$name=$value") } + " " + command

    fun powershell(variables: List<Pair<String, String>>, command: String): String =
        (powershellAssignments(variables) + command).joinToString("; ")

    fun launchLine(variables: List<Pair<String, String>>, command: String, usesPowerShell: Boolean): AgentLaunchLine {
        val line = { assigned: List<Pair<String, String>> -> if (usesPowerShell) powershell(assigned, command) else posix(assigned, command) }
        val values = variables.map { it.second }
        val written = values.map { (if (usesPowerShell) ShellQuoting.powershell(it) else ShellQuoting.posix(it)).removeSurrounding("'") }
        return AgentLaunchLine(line(variables), line(variables.map { (name, _) -> name to Redactor.HIDDEN_PLACEHOLDER }), (values + written).distinct())
    }

    fun powershellAssignments(variables: List<Pair<String, String>>): List<String> =
        variables.map { (name, value) -> "\$env:$name = ${ShellQuoting.powershell(value)}" }
}

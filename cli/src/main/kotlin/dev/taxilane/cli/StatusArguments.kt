package dev.taxilane.cli

private val STATUS_FLAGS = setOf("--json", "--all", "--watch")

internal fun parseStatus(rest: List<String>): CliCommand.Status {
    val flags = mutableSetOf<String>()
    var interval: String? = null
    val paths = mutableListOf<String>()
    val remaining = ArrayDeque(rest)
    while (remaining.isNotEmpty()) {
        val argument = remaining.removeFirst()
        when {
            argument in STATUS_FLAGS -> flags += argument
            argument == "--interval" -> interval = remaining.valueOf(argument)
            argument.startsWith("-") -> throw UsageException("unknown option '$argument' for 'status'")
            else -> paths += argument
        }
    }
    checkStatusOptions(flags, paths, interval)
    val seconds = interval?.toInt() ?: DEFAULT_WATCH_INTERVAL_SECONDS
    return CliCommand.Status("--json" in flags, paths.firstOrNull(), "--all" in flags, "--watch" in flags, seconds)
}

private fun checkStatusOptions(flags: Set<String>, paths: List<String>, interval: String?) {
    val problem = when {
        paths.size > 1 -> "'status' takes at most one path"
        "--all" in flags && paths.isNotEmpty() -> "'--all' can't be used with a path"
        "--watch" in flags && "--json" !in flags -> "'--watch' needs '--json'"
        interval != null && "--watch" !in flags -> "'--interval' needs '--watch'"
        interval != null && (interval.toIntOrNull() ?: 0) < 1 -> "the interval must be a whole number of seconds of at least 1"
        else -> null
    }
    problem?.let { throw UsageException(it) }
}

package dev.taxilane.domain.model

private val NEVER_ENDING_TASK = Regex("(hotMcpServer|hotRun)([A-Z][A-Za-z0-9]*)?")

fun isNeverEndingTask(requested: String): Boolean {
    val task = requested.substringAfterLast(':')
    return !requested.startsWith("-") && !task.endsWith("Async") && NEVER_ENDING_TASK.matches(task)
}

fun requestsNeverEndingTask(requested: List<String>): Boolean = requested.any(::isNeverEndingTask)

package dev.taxilane.domain.model

internal class KnownPaths(paths: Collection<String>) {
    private val paths = paths.map { withSlashes(it).trimEnd('/') }.filter { it.isNotEmpty() }.distinct().sortedByDescending { it.length }

    fun endAt(line: String, start: Int): Int? {
        val text = withSlashes(line)
        return paths.firstOrNull { text.startsWith(it, start, ignoreCase = true) && BOUNDARY.matchesAt(text, start + it.length) }
            ?.let { start + it.length }
    }

    private fun withSlashes(text: String): String = text.replace('\\', '/')

    private companion object {
        private val BOUNDARY = Regex("[^\\p{L}\\p{N}_\\s/]*(?:[\\s/]|$)")
    }
}

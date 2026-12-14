package dev.taxilane.architecture

object SystemBranches {

    private val use = Regex("""\bisMacOs\b""")
    private val tolerated = listOf(
        Regex("""^\s*import\s"""),
        Regex("""\bval isMacOs\s*:"""),
        Regex(""":\s*Boolean\s*=\s*isMacOs\s*[,)]?\s*(\{.*)?$"""),
        Regex(""":\s*Boolean\s*=\s*isMacOs\s*\)\s*(:[^=]*)?=?"""),
        Regex("""(?:(?<=\w)(?<!\bif)(?<!\bwhen)\(|,)\s*(\w+\s*=\s*)?isMacOs\s*[,)]"""),
        Regex("""^\s*(\w+\s*=\s*)?isMacOs\s*,?\s*$"""),
    )

    private fun branches(code: String): Boolean = use.containsMatchIn(code) && tolerated.none { it.containsMatchIn(code) }

    fun violations(tree: SourceTree, exceptions: Map<String, Int>): List<String> {
        val found = tree.production("desktopApp").associate { source ->
            source to source.scanned.code.withIndex().filter { (_, code) -> branches(code) }.map { it.index + 1 }
        }.filterValues { it.isNotEmpty() }
        val over = found.flatMap { (source, lines) ->
            val allowed = exceptions[source.path] ?: 0
            if (lines.size <= allowed) emptyList()
            else lines.map { "${source.location(it)}: reads isMacOs outside a parameter default or an argument; take the system as a parameter defaulting to isMacOs so tests cover every system's path" }
        }
        val counts = found.mapKeys { it.key.path }.mapValues { it.value.size }
        val stale = exceptions.filter { (path, allowed) -> (counts[path] ?: 0) < allowed }
            .map { (path, allowed) -> "$path: reads isMacOs on ${counts[path] ?: 0} lines, lower its system branch exception from $allowed" }
        return over + stale
    }
}

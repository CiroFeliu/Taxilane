package dev.taxilane.architecture

object Ratchet {

    private val capsBlock = Regex("""val FILE_LENGTH_CAPS[^=]*=\s*mapOf\((.*?)\n\)""", RegexOption.DOT_MATCHES_ALL)
    private val capEntry = Regex("""(\w+)\("([^"]+)"\)\s+to\s+(\d+)""")
    private val baselineEntry = Regex("<ID>(.*?)</ID>")
    private val defaultsBlocks = listOf("USE_CASE_DEFAULT_EXCEPTIONS", "ENGINE_DEFAULT_EXCEPTIONS")
        .associateWith { Regex("""val $it[^=]*=\s*mapOf\((.*?)\n\)""", RegexOption.DOT_MATCHES_ALL) }
    private val defaultsEntry = Regex(""""(\w+)"\s+to\s+(\d+)""")
    private val discardsBlock = Regex("""val DISCARDED_FAILURE_EXCEPTIONS[^=]*=\s*mapOf\((.*?)\n\)""", RegexOption.DOT_MATCHES_ALL)
    private val legacyFakeCap = Regex("""const val LEGACY_FILE_MANAGER_FAKE_USERS = (\d+)""")

    fun counts(exceptionsText: String): Map<String, Int> {
        val defaults = defaultsBlocks.flatMap { (list, pattern) ->
            val block = pattern.find(exceptionsText)?.groupValues?.get(1).orEmpty()
            defaultsEntry.findAll(block).map { "$list[${it.groupValues[1]}]" to it.groupValues[2].toInt() }
        }.toMap()
        val discardsText = discardsBlock.find(exceptionsText)?.groupValues?.get(1).orEmpty()
        val discards = capEntry.findAll(discardsText).associate { "DISCARDED_FAILURE_EXCEPTIONS[${it.groupValues[2]}]" to it.groupValues[3].toInt() }
        val legacy = legacyFakeCap.find(exceptionsText)?.let { mapOf("LEGACY_FILE_MANAGER_FAKE_USERS" to it.groupValues[1].toInt()) }.orEmpty()
        return defaults + discards + legacy
    }

    fun loosenedCounts(base: Map<String, Int>, head: Map<String, Int>): List<String> {
        val listsInBase = base.keys.map { it.substringBefore('[') }.toSet()
        return head.filterKeys { it.substringBefore('[') in listsInBase }.mapNotNull { (key, count) -> loosenedCount(key, base[key], count) }
    }

    private fun loosenedCount(key: String, baseCount: Int?, count: Int): String? =
        when (baseCount) {
            null -> "$key: added with $count; exception counts never grow"
            in 0 until count -> "$key: raised from $baseCount to $count; exception counts never grow"
            else -> null
        }

    fun caps(exceptionsText: String): Map<String, Int> {
        val block = capsBlock.find(exceptionsText)?.groupValues?.get(1).orEmpty()
        return capEntry.findAll(block).associate { "${it.groupValues[1]}(\"${it.groupValues[2]}\")" to it.groupValues[3].toInt() }
    }

    fun loosenedCaps(base: Map<String, Int>, head: Map<String, Int>): List<String> = head.mapNotNull { (file, cap) ->
        when (val baseCap = base[file]) {
            null -> "$file: added to the file length caps with $cap; files are never added to the caps"
            in 0 until cap -> "$file: cap raised from $baseCap to $cap; caps are never raised"
            else -> null
        }
    }

    fun baselineEntries(baselineText: String?): Set<String> =
        baselineText?.let { text -> baselineEntry.findAll(text).map { it.groupValues[1] }.toSet() }.orEmpty()

    data class Baseline(val path: String, val base: String?, val head: String)

    fun addedBaselineEntries(baselines: List<Baseline>): List<String> =
        if (baselines.all { it.base == null }) {
            emptyList()
        } else {
            baselines.flatMap { addedBaselineEntries(it.path, it.base, it.head) }
        }

    fun addedBaselineEntries(path: String, base: String?, head: String): List<String> =
        (baselineEntries(head) - baselineEntries(base)).sorted()
            .map { "$path: new baseline entry $it; baselines are never regenerated to add findings" }
}

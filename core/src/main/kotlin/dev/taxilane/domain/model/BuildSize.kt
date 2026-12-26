package dev.taxilane.domain.model

enum class BuildSize(val key: String, val halves: Int) {
    SMALL("small", 1),
    FULL("full", 2),
    ;

    companion object {
        fun of(key: String?): BuildSize = entries.firstOrNull { it.key == key } ?: FULL
    }
}

data class SlotAmount(val halves: Int) {

    val isWhole: Boolean
        get() = halves % HALVES_PER_SLOT == 0

    fun fills(limit: Int): Boolean = halves >= limit * HALVES_PER_SLOT

    fun exceeds(limit: Int): Boolean = halves > limit * HALVES_PER_SLOT

    fun text(decimalMark: Char = '.'): String = "${halves / HALVES_PER_SLOT}" + if (isWhole) "" else "${decimalMark}5"

    operator fun plus(size: BuildSize): SlotAmount = SlotAmount(halves + size.halves)

    private companion object {
        const val HALVES_PER_SLOT = 2
    }
}

val List<BuildSlot>.slotsInUse: SlotAmount
    get() = SlotAmount(sumOf { it.size.halves })

val WaitTicket.buildSize: BuildSize
    get() = BuildSize.of(request)

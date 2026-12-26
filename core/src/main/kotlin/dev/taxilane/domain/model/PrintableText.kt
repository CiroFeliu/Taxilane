package dev.taxilane.domain.model

private const val EMOJI_SELECTOR = 0xFE0F
private const val KEYCAP = 0x20E3
private val KEYCAP_BASES = "0123456789#*".map { it.code }.toSet()

private val INVISIBLE_CATEGORIES =
    setOf(Character.CONTROL, Character.FORMAT, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR).map { it.toInt() }.toSet()

private val BLANK_CHARACTERS = listOf(
    0x034F..0x034F,
    0x115F..0x1160,
    0x17B4..0x17B5,
    0x180B..0x180F,
    0x2065..0x2065,
    0x2800..0x2800,
    0x3164..0x3164,
    0xFE00..0xFE0F,
    0xFFA0..0xFFA0,
    0xFFF0..0xFFF8,
    0xE0000..0xE0FFF,
)

fun invisibleCharacters(text: String): List<Int> {
    val codePoints = text.codePoints().toArray()
    return codePoints.filterIndexed { index, _ -> isInvisibleAt(codePoints, index) }
}

fun hasInvisibleCharacters(text: String): Boolean = invisibleCharacters(text).isNotEmpty()

fun printable(text: String): String = escaped(text, ::isInvisibleAt)

fun printableCommand(line: String): String =
    escaped(line) { codePoints, index -> isInvisibleAt(codePoints, index) || isUnusualSpace(codePoints[index]) }

private fun isUnusualSpace(codePoint: Int): Boolean =
    codePoint != ' '.code && Character.getType(codePoint) == Character.SPACE_SEPARATOR.toInt()

private fun escaped(text: String, isEscapedAt: (IntArray, Int) -> Boolean): String {
    val codePoints = text.codePoints().toArray()
    return codePoints.withIndex().joinToString("") { (index, codePoint) ->
        val characters = Character.toChars(codePoint)
        if (isEscapedAt(codePoints, index)) characters.joinToString("") { "\\u%04x".format(it.code) } else characters.concatToString()
    }
}

fun printableLines(text: String): String = text.split("\r\n", "\n").joinToString("\n", transform = ::printable)

private fun isInvisibleAt(codePoints: IntArray, index: Int): Boolean {
    val codePoint = codePoints[index]
    if (codePoint == EMOJI_SELECTOR) return !selectsEmojiAt(codePoints, index)
    return Character.getType(codePoint) in INVISIBLE_CATEGORIES || BLANK_CHARACTERS.any { codePoint in it }
}

private fun selectsEmojiAt(codePoints: IntArray, index: Int): Boolean {
    val previous = codePoints.getOrNull(index - 1) ?: return false
    val next = codePoints.getOrNull(index + 1)
    return if (previous in KEYCAP_BASES) next == KEYCAP else Character.isEmoji(previous) && !Character.isEmojiPresentation(previous)
}

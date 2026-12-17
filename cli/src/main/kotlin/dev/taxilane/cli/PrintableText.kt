package dev.taxilane.cli

private val UNPRINTABLE = Regex("[\\p{Cc}\\p{Cf}\\u2028\\u2029]")

internal fun printable(text: String): String =
    text.replace(UNPRINTABLE) { "\\u%04x".format(it.value.single().code) }

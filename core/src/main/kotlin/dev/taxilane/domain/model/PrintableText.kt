package dev.taxilane.domain.model

private val UNPRINTABLE = Regex("[\\p{Cc}\\p{Cf}\\u2028\\u2029]")

fun printable(text: String): String =
    text.replace(UNPRINTABLE) { match -> match.value.map { "\\u%04x".format(it.code) }.joinToString("") }

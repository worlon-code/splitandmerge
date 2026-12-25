package com.splitandmerge.mkvslice.util.format

/** The size in a typed text such as "1.5" or "1,5", or null when it isn't a size above zero. */
fun parseSizeInput(text: String): Float? {
    val typed = text.trim().replace(',', '.')
    if (!PLAIN_NUMBER.matches(typed)) return null
    return typed.toFloatOrNull()?.takeIf { it > 0f && it.isFinite() }
}

/** 9.0 reads "9", and 1.5 stays "1.5". */
fun sizeInputText(size: Float): String =
    if (size <= 0f) "" else size.toString().removeSuffix(".0")

private val PLAIN_NUMBER = Regex("[0-9]+\\.?[0-9]*|\\.[0-9]+")

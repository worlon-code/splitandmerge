package com.splitandmerge.mkvslice.util.format

/** Sorts names the way people read them, so that "part 2" comes before "part 10". */
val naturalOrder: Comparator<String> = Comparator { a, b ->
    val left = NUMBER_OR_TEXT.findAll(a.lowercase()).map { it.value }.toList()
    val right = NUMBER_OR_TEXT.findAll(b.lowercase()).map { it.value }.toList()
    for (i in 0 until minOf(left.size, right.size)) {
        val order = compareChunks(left[i], right[i])
        if (order != 0) return@Comparator order
    }
    val byLength = left.size.compareTo(right.size)
    if (byLength != 0) byLength else a.compareTo(b)
}

private val NUMBER_OR_TEXT = Regex("[0-9]+|[^0-9]+")

private fun compareChunks(a: String, b: String): Int {
    if (!a[0].isAsciiDigit() || !b[0].isAsciiDigit()) return a.compareTo(b)
    // By length first, so that a number of any size can be compared
    val x = a.trimStart('0')
    val y = b.trimStart('0')
    return if (x.length != y.length) x.length.compareTo(y.length) else x.compareTo(y)
}

private fun Char.isAsciiDigit() = this in '0'..'9'

package com.splitandmerge.mkvslice.util.format

import java.net.URLDecoder

/**
 * The name of the folder behind a saved address, worked out from the address alone. Some storage
 * apps use numbers in their addresses, and those give [UNNAMED_FOLDER].
 */
fun folderNameFromAddress(address: String): String {
    if (address.isBlank()) return ""
    val path = address.substringBefore('?').substringBefore('#')
    val folder = path.substringAfter("/tree/", missingDelimiterValue = "")
        .substringBefore("/document/")
        .ifEmpty { return if (path.startsWith("file:")) decode(path).trimEnd('/').substringAfterLast('/') else UNNAMED_FOLDER }
    val id = decode(folder)
    val volume = id.substringBefore(':')
    val inVolume = id.substringAfter(':', missingDelimiterValue = "").trimEnd('/')
    return when {
        id == "downloads" -> "Downloads"
        inVolume.isEmpty() && volume == "primary" -> "Internal storage"
        inVolume.isEmpty() && VOLUME_ID.matches(volume) -> "SD card"
        inVolume.isEmpty() || inVolume.all { it.isDigit() } && volume != "primary" -> UNNAMED_FOLDER
        else -> inVolume.substringAfterLast('/')
    }
}

/**
 * Where a saved folder is, "Movies / Split / Sample Movie One". [address] may be the folder itself or a
 * file in it when [isFile] is set. Empty when the address doesn't tell.
 */
fun folderPathFromAddress(address: String, isFile: Boolean = false): String {
    val path = address.substringBefore('?').substringBefore('#')
    val tree = path.substringAfter("/tree/", "").substringBefore("/document/")
    val id = decode(path.substringAfter("/document/", tree)).trimEnd('/')
    val volume = id.substringBefore(':', "")
    val inVolume = id.substringAfter(':', "").let { if (isFile) it.substringBeforeLast('/', "") else it }
    val start = when {
        volume == "primary" -> if (inVolume.isEmpty()) "Internal storage" else null
        VOLUME_ID.matches(volume) -> "SD card"
        else -> return ""
    }
    return (listOfNotNull(start) + inVolume.split('/').filter { it.isNotEmpty() }).joinToString(" / ")
}

private fun decode(text: String): String = try {
    URLDecoder.decode(text.replace("+", "%2B"), "UTF-8")
} catch (e: IllegalArgumentException) {
    text
}

const val UNNAMED_FOLDER = "Selected folder"

private val VOLUME_ID = Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}")

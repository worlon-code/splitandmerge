package com.splitandmerge.mkvslice.ui.logs

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** "Today", "Yesterday" or "3 days ago". Of several files from one day, each also says until when it goes. */
internal fun dayText(file: LogFile, all: List<LogFile>, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    fun dayOf(other: LogFile) = Instant.ofEpochMilli(other.lastModified).atZone(zone).toLocalDate()
    val day = dayOf(file)
    val days = ChronoUnit.DAYS.between(day, today)
    val words = when {
        days == 0L -> "Today"
        days == 1L -> "Yesterday"
        days > 1L -> "$days days ago"
        else -> day.toString()
    }
    if (all.count { dayOf(it) == day } < 2) return words
    return "$words, until " + Instant.ofEpochMilli(file.lastModified).atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"))
}

private val fullTime = Regex("""^\d{4}-\d{2}-\d{2}T(\d{2}:\d{2}:\d{2})\S*\s*""")

/** The clock time of a line and the rest of it. The date is above the list already, and stays in the shared file. */
internal fun splitTime(line: String): Pair<String, String> {
    val match = fullTime.find(line) ?: return "" to line
    return match.groupValues[1] to line.substring(match.range.last + 1)
}

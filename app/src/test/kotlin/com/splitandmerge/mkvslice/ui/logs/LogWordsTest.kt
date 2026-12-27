package com.splitandmerge.mkvslice.ui.logs

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class LogWordsTest {

    private val today = LocalDate.of(2026, 5, 10)

    private fun file(daysAgo: Long, hour: Int = 9) =
        LogFile("$daysAgo-$hour", 1, today.minusDays(daysAgo).atTime(hour, 5).toInstant(ZoneOffset.UTC).toEpochMilli())

    @Test
    fun filesAreNamedByDay() {
        val files = listOf(file(0), file(1), file(4))
        assertEquals(listOf("Today", "Yesterday", "4 days ago"), files.map { dayText(it, files, today, ZoneOffset.UTC) })
    }

    @Test
    fun twoFilesOfOneDayCanBeToldApart() {
        val files = listOf(file(0, 18), file(0, 9), file(1))
        assertEquals(listOf("Today, until 18:05", "Today, until 09:05", "Yesterday"), files.map { dayText(it, files, today, ZoneOffset.UTC) })
    }

    @Test
    fun onlyTheClockTimeIsShown() {
        assertEquals("20:14:02" to "I/Jobs: Split done", splitTime("2026-05-10T20:14:02.123456+05:30  I/Jobs: Split done"))
        assertEquals("" to "\tat some.Place", splitTime("\tat some.Place"))
    }
}

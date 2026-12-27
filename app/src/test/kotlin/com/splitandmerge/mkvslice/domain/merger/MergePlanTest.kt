package com.splitandmerge.mkvslice.domain.merger

import com.splitandmerge.mkvslice.engine.ChapterInfo
import com.splitandmerge.mkvslice.engine.FormatInfo
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MergePlanTest {

    private fun part(
        duration: Double,
        exactSeconds: String? = null,
        streams: List<StreamInfo> = listOf(
            StreamInfo(0, "video", "h264", startTime = 0.0, endTime = duration),
            StreamInfo(1, "audio", "aac", startTime = 0.0, endTime = duration)
        ),
        chapters: List<ChapterInfo> = emptyList(),
        startTime: Double = 0.0,
        tags: Map<String, String> = emptyMap()
    ) = ProbeResult(
        FormatInfo(
            "part.mkv", streams.size, "matroska", duration, 1000L, 800L, startTime,
            tags + listOfNotNull(exactSeconds?.let { "MKVSLICE_PART_SECONDS" to it })
        ),
        streams, chapters
    )

    private fun List<String>.after(argument: String) = this[indexOf(argument) + 1]

    @Test
    fun `parts of one video start exactly where the one before was cut`() {
        val plan = MergePlan(listOf(part(20.08, "20.000000"), part(20.08, "20.000000"), part(15.0)))
        assertEquals(listOf(20.0, 20.0, null), plan.offsetsToNext)
        assertEquals(55.0, plan.totalSeconds, 0.0001)
    }

    @Test
    fun `sound that starts before the picture does not shift the next part`() {
        val soundFirst = listOf(
            StreamInfo(0, "video", "h264", startTime = 0.05, endTime = 20.05),
            StreamInfo(1, "audio", "aac", startTime = 0.0, endTime = 20.0)
        )
        val plan = MergePlan(listOf(part(20.05, "20.0"), part(20.05, streams = soundFirst)))
        assertEquals(19.95, plan.offsetsToNext[0]!!, 0.0001)
    }

    @Test
    fun `parts from older versions are measured`() {
        val old = part(
            20.12,
            streams = listOf(
                StreamInfo(0, "video", "h264", startTime = 0.0, endTime = 20.12),
                StreamInfo(1, "audio", "aac", startTime = 0.0, endTime = 20.0)
            )
        )
        // The few extra pictures at the end are in the next part too
        assertEquals(20.0, MergePlan(listOf(old, old), namedLikeOurs = true).offsetsToNext[0]!!, 0.0001)
    }

    @Test
    fun `separate videos are left for FFmpeg to line up`() {
        val plan = MergePlan(listOf(part(20.0), part(10.0)))
        assertEquals(listOf(null, null), plan.offsetsToNext)
        assertEquals(30.0, plan.totalSeconds, 0.0001)
    }

    @Test
    fun `chapters move to their place in the merged video and a cut chapter is joined again`() {
        val plan = MergePlan(
            listOf(
                part(20.0, "20.0", chapters = listOf(ChapterInfo(0.0, 12.0, "One"), ChapterInfo(12.0, 20.0, "Two"))),
                part(10.0, chapters = listOf(ChapterInfo(0.0, 4.0, "Two"), ChapterInfo(4.0, 10.0, "Three")))
            )
        )
        assertEquals(
            listOf(ChapterInfo(0.0, 12.0, "One"), ChapterInfo(12.0, 24.0, "Two"), ChapterInfo(24.0, 30.0, "Three")),
            plan.chapters
        )
    }

    @Test
    fun `chapters of separate videos are never joined`() {
        val video = part(10.0, chapters = listOf(ChapterInfo(0.0, 10.0, "Intro")))
        assertEquals(
            listOf(ChapterInfo(0.0, 10.0, "Intro"), ChapterInfo(10.0, 20.0, "Intro")),
            MergePlan(listOf(video, video)).chapters
        )
    }

    @Test
    fun `the metadata file has the tags and chapters, with special characters kept`() {
        val plan = MergePlan(
            listOf(
                part(
                    10.0, "10.0",
                    chapters = listOf(ChapterInfo(0.0, 10.0, "A=B; #1")),
                    tags = mapOf("title" to "My film", "ENCODER" to "Lavf")
                )
            )
        )
        assertEquals(
            ";FFMETADATA1\n" +
                "title=My film\n" +
                "[CHAPTER]\nTIMEBASE=1/1000000\nSTART=0\nEND=10000000\ntitle=A\\=B\\; \\#1\n",
            plan.metadataFile()
        )
    }

    @Test
    fun `the command keeps default and forced tracks and leaves covers out`() {
        val streams = listOf(
            StreamInfo(0, "video", "h264", disposition = mapOf("default" to 1)),
            StreamInfo(1, "audio", "ac3", disposition = mapOf("default" to 0)),
            StreamInfo(2, "subtitle", "ass", disposition = mapOf("default" to 1, "forced" to 1)),
            StreamInfo(3, "attachment", "ttf"),
            StreamInfo(4, "video", "mjpeg", disposition = mapOf("attached_pic" to 1))
        )
        val cmd = MergePlan(listOf(part(10.0, streams = streams))).command("list.txt", "meta.txt", "out.mkv")

        assertEquals(listOf("0:0", "0:1", "0:2"), cmd.windowed(2).filter { it[0] == "-map" }.map { it[1] })
        assertEquals("default", cmd.after("-disposition:0"))
        assertEquals("0", cmd.after("-disposition:1"))
        assertEquals("default+forced", cmd.after("-disposition:2"))
        assertEquals("1", cmd.after("-map_chapters"))
        assertEquals("copy", cmd.after("-c"))
        assertEquals("out.mkv", cmd.last())
    }

    @Test
    fun `a picture that two parts of one video both have goes in once`() {
        fun filter(vararg parts: ProbeResult) =
            MergePlan(parts.toList()).command("list.txt", "meta.txt", "out.mkv").let { if ("-bsf:v" in it) it.after("-bsf:v") else null }
        assertTrue(filter(part(10.0, "9.9"), part(10.0))!!.startsWith("noise=drop=if(key\\,"))
        assertNull("separate videos are joined as they are", filter(part(10.0), part(10.0)))
    }

    @Test
    fun `parts that could not be examined are joined the plain way`() {
        val cmd = MergePlan(listOf(part(10.0, streams = emptyList()))).command("list.txt", "meta.txt", "out.mkv")
        assertEquals(
            listOf(
                "-hide_banner", "-y", "-f", "concat", "-safe", "0", "-i", "list.txt",
                "-map", "0:v?", "-map", "0:a?", "-map", "0:s?", "-c", "copy", "out.mkv"
            ),
            cmd
        )
        assertFalse("meta.txt" in cmd)
    }

    @Test
    fun `a length that makes no sense is ignored`() {
        assertNull(MergePlan(listOf(part(10.0, "0"), part(10.0))).offsetsToNext[0])
        assertTrue(MergePlan(listOf(part(10.0, "abc"), part(10.0))).offsetsToNext.all { it == null })
    }
}

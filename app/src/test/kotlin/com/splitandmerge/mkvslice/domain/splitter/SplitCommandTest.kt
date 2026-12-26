package com.splitandmerge.mkvslice.domain.splitter

import com.splitandmerge.mkvslice.domain.tracks.AttachedFile
import com.splitandmerge.mkvslice.engine.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SplitCommandTest {

    private fun List<String>.after(argument: String) = this[indexOf(argument) + 1]

    @Test
    fun `a middle part is cut at its exact keyframes and keeps every track Matroska can hold`() {
        val middle = SplitCommand.build("in.mkv", "out.mkv", startSec = 10.0, endSec = 25.5, isLastPart = false)
        assertEquals(
            listOf(
                "-hide_banner", "-y",
                "-seek_timestamp", "1",
                "-ss", "9.999995",
                "-i", "in.mkv",
                "-t", "15.500000",
                "-map", "0", "-map", "-0:d?",
                "-c", "copy",
                "-copypriorss", "0",
                "-bsf:v", "noise=drop=lt(pts*0.001\\,-0.001)+gte(pts*0.001\\,15.499000)*not(key)",
                "-avoid_negative_ts", "make_zero",
                "-map_metadata", "0",
                "-map_chapters", "0",
                "-metadata", "MKVSLICE_PART_SECONDS=15.500000",
                "-f", "matroska",
                "out.mkv"
            ),
            middle
        )
    }

    @Test
    fun `a cut never falls after its own keyframe, whose time was rounded`() {
        // The keyframe is stored at 3.1332075, and reported as 3.133208
        val part = SplitCommand.build("in.mp4", "out.mkv", startSec = 3.133208, endSec = 6.33308, isLastPart = false)
        assertTrue(part.after("-ss").toDouble() < 3.1332075)
        val first = SplitCommand.build("in.mp4", "out.mkv", startSec = 0.0, endSec = 3.133208, isLastPart = false)
        assertEquals("the first part ends where the next one starts", part.after("-ss"), first.after("-t"))
    }

    @Test
    fun `the first part has nothing before it to leave out`() {
        val first = SplitCommand.build("in.mkv", "out.mkv", startSec = 0.0, endSec = 10.0, isLastPart = false)
        assertFalse("-copypriorss" in first)
        assertFalse("looking for 0 skips sound that is stored before it", "-ss" in first)
        assertTrue("-t" in first)
        assertEquals("noise=drop=gte(pts*0.001\\,9.999000)*not(key)", first.after("-bsf:v"))
    }

    @Test
    fun `the next part's keyframe is only kept when a picture before it can need it`() {
        fun part(keeps: Boolean) = SplitCommand.build(
            "in.mp4", "out.mkv", startSec = 0.0, endSec = 10.0, isLastPart = false, keepsNextKeyframe = keeps
        ).after("-bsf:v")
        assertEquals("noise=drop=gte(pts*0.001\\,9.999000)", part(keeps = false))
        assertEquals("noise=drop=gte(pts*0.001\\,9.999000)*not(key)", part(keeps = true))
    }

    @Test
    fun `the last part runs to the end and has no length written into it`() {
        val last = SplitCommand.build("in.mkv", "out.mkv", startSec = 25.5, endSec = 40.0, isLastPart = true)
        assertTrue("-copypriorss" in last)
        assertFalse("-t" in last)
        assertEquals("noise=drop=lt(pts*0.001\\,-0.001)", last.after("-bsf:v"))
        assertEquals("MKVSLICE_PART_SECONDS=", last.after("-metadata"))
    }

    @Test
    fun `a video kept in one piece loses no pictures`() {
        val only = SplitCommand.build("in.mkv", "out.mkv", startSec = 0.0, endSec = 40.0, isLastPart = true)
        assertFalse("-bsf:v" in only)
    }

    @Test
    fun `the first part's length counts from the first picture`() {
        val streams = listOf(StreamInfo(0, "video", "h264", startTime = 1.4))
        val first = SplitCommand.build("in.ts", "out.mkv", 0.0, 11.4, isLastPart = false, streams = streams)
        assertEquals("MKVSLICE_PART_SECONDS=10.000000", first.after("-metadata"))
    }

    @Test
    fun `tracks that were left out don't go into the part, and the rest are counted without them`() {
        val streams = listOf(
            StreamInfo(0, "video", "h264"), StreamInfo(1, "audio", "aac"), StreamInfo(2, "audio", "ac3"),
            StreamInfo(3, "subtitle", "subrip"), StreamInfo(4, "subtitle", "mov_text")
        )
        val cmd = SplitCommand.build(
            "in.mp4", "out.mkv", 5.0, 10.0, isLastPart = false, streams = streams, leftOut = setOf(3, 1)
        )
        assertEquals(listOf("0", "-0:d?", "-0:1", "-0:3"), cmd.indices.filter { cmd[it] == "-map" }.map { cmd[it + 1] })
        assertEquals("the first subtitle of the part", "subrip", cmd.after("-c:s:0"))
        assertTrue("-bsf:s:0" in cmd)
        assertFalse("-c:s:1" in cmd)
    }

    @Test
    fun `MP4 subtitles are turned into text that Matroska can hold, and nothing else is converted`() {
        val streams = listOf(
            StreamInfo(0, "video", "h264"),
            StreamInfo(1, "subtitle", "subrip"),
            StreamInfo(2, "subtitle", "mov_text")
        )
        val cmd = SplitCommand.build("in.mp4", "out.mkv", 0.0, 10.0, isLastPart = false, streams = streams)
        assertEquals("subrip", cmd.after("-c:s:1"))
        assertEquals("copy", cmd.after("-c"))
        assertFalse("-c:s:0" in cmd)
    }

    @Test
    fun `a converted subtitle from before the cut stays out of the next part`() {
        val streams = listOf(
            StreamInfo(0, "video", "h264"),
            StreamInfo(1, "subtitle", "subrip"),
            StreamInfo(2, "subtitle", "mov_text")
        )
        val next = SplitCommand.build("in.mp4", "out.mkv", 10.0, 20.0, isLastPart = false, streams = streams)
        assertEquals("noise=drop=lt(pts\\,-1)", next.after("-bsf:s:1"))
        assertFalse("-bsf:s:0" in next)
        val first = SplitCommand.build("in.mp4", "out.mkv", 0.0, 10.0, isLastPart = false, streams = streams)
        assertFalse(first.any { it.startsWith("-bsf:s") })
    }

    @Test
    fun `a cover is attached after the fonts and not copied as a video track`() {
        val streams = listOf(
            StreamInfo(0, "video", "h264"),
            StreamInfo(1, "attachment", "ttf"),
            StreamInfo(2, "video", "mjpeg", disposition = mapOf("attached_pic" to 1))
        )
        val cover = AttachedFile(File("/cache/attached_cover_0"), "image/jpeg", "cover.jpg")
        val cmd = SplitCommand.build("in.mkv", "out.mkv", 0.0, 10.0, false, streams, listOf(cover))

        assertTrue(cmd.windowed(2).any { it == listOf("-map", "-0:2") })
        assertEquals(cover.file.absolutePath, cmd.after("-attach"))
        assertTrue(cmd.windowed(2).any { it == listOf("-metadata:s:t:1", "mimetype=image/jpeg") })
        assertTrue(cmd.windowed(2).any { it == listOf("-metadata:s:t:1", "filename=cover.jpg") })
    }
}

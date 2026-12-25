package com.splitandmerge.mkvslice.domain.tracks

import com.splitandmerge.mkvslice.engine.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AttachedFilesTest {

    private val dir = File("/cache")
    private val video = StreamInfo(0, "video", "h264")
    private val font = StreamInfo(1, "attachment", "ttf", attachmentName = "Film Sans.ttf", attachmentMimeType = "font/ttf")
    private val cover = StreamInfo(2, "video", "png", disposition = mapOf("attached_pic" to 1))

    @Test
    fun `nothing is run for a video without attached files`() {
        assertNull(AttachedFiles.extraction("in.mkv", listOf(video), dir, fonts = true))
        assertNull(AttachedFiles.extraction("in.mkv", listOf(video, font), dir, fonts = false))
    }

    @Test
    fun `fonts and covers are taken out under names of our own`() {
        val extraction = AttachedFiles.extraction("in.mkv", listOf(video, font, cover), dir, fonts = true)!!
        assertEquals(
            listOf(
                AttachedFile(File(dir, "attached_font_0"), "font/ttf", "Film Sans.ttf"),
                AttachedFile(File(dir, "attached_cover_0"), "image/png", "cover.png")
            ),
            extraction.files
        )
        // Reading the attachments is an input option, so it stands before the input
        assertTrue(extraction.command.indexOf("-dump_attachment:t:0") < extraction.command.indexOf("-i"))
        assertTrue(extraction.command.windowed(2).any { it == listOf("-map", "0:2") })
    }

    @Test
    fun `attached files are numbered after the ones that are already there`() {
        val file = AttachedFile(File(dir, "attached_font_0"), "font/ttf", "Film Sans.ttf")
        assertEquals(
            listOf(
                "-attach", file.file.absolutePath,
                "-metadata:s:t:3", "mimetype=font/ttf",
                "-metadata:s:t:3", "filename=Film Sans.ttf"
            ),
            AttachedFiles.attachArguments(listOf(file), existing = 3)
        )
    }
}

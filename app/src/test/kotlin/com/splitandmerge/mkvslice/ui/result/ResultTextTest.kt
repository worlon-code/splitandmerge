package com.splitandmerge.mkvslice.ui.result

import com.splitandmerge.mkvslice.ui.components.folderOfFile
import com.splitandmerge.mkvslice.util.format.folderPathFromAddress
import org.junit.Assert.assertEquals
import org.junit.Test

class ResultTextTest {

    private val tree = "content://com.android.externalstorage.documents/tree/primary%3AMovies"

    @Test
    fun `a folder is told as a path`() {
        assertEquals("Movies", folderPathFromAddress(tree))
        assertEquals("Movies / Film One", folderPathFromAddress("$tree/document/primary%3AMovies%2FFilm%20One"))
        assertEquals("Movies / Merged", folderPathFromAddress("$tree/document/primary%3AMovies%2FMerged%2FFilm.mkv", isFile = true))
        assertEquals("Internal storage", folderPathFromAddress("$tree/document/primary%3AFilm.mkv", isFile = true))
        assertEquals("SD card / Movies", folderPathFromAddress("content://x/tree/1A2B-3C4D%3AMovies"))
        // Addresses that only their own app can read
        assertEquals("", folderPathFromAddress("content://downloads/document/12345"))
        assertEquals("", folderPathFromAddress(""))
    }

    @Test
    fun `the folder of a file`() {
        assertEquals("primary:Movies", folderOfFile("primary:Movies/Film.mkv"))
        assertEquals("primary:", folderOfFile("primary:Film.mkv"))
    }

    @Test
    fun `a part tells its length or its place`() {
        val part = OutputFile("a.mkv", 0L, "", 60.0, 150.0)
        assertEquals("1:30 · Size not known", partLine(part, isPlaceInVideo = false))
        assertEquals("1:00 to 2:30 · Size not known", partLine(part, isPlaceInVideo = true))
        assertEquals("Size not known", partLine(OutputFile("b", 0L, ""), isPlaceInVideo = true))
        assertEquals("1 part saved", savedText(1))
        assertEquals("3 parts saved", savedText(3))
    }

    @Test
    fun `the new video's rows have what is there`() {
        val state = MergeResultUiState(
            outputFilename = "a.mp4", outputUri = "$tree/document/primary%3AMovies%2Fa.mp4", audioTracks = 1, subtitleTracks = 0,
            chapterCount = 4, attachmentCount = 0, timeTakenMs = 61_000L
        )
        assertEquals(
            listOf("Audio" to "1 track", "Subtitles" to "None", "Chapters" to "4", "Container" to "MP4", "Saved in" to "Movies", "Time taken" to "1 min 1 s"),
            mergeFacts(state)
        )
        val smooth = mergeFacts(state.copy(isSmooth = true, longestJumpSeconds = 1.04, attachmentCount = 2)).map { it.first }
        assertEquals(listOf("Jumps", "Audio", "Subtitles", "Chapters", "Attachments", "Container", "Saved in"), smooth)
    }
}

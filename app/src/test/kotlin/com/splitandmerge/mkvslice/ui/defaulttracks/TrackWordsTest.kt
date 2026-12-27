package com.splitandmerge.mkvslice.ui.defaulttracks

import com.splitandmerge.mkvslice.domain.defaulttracks.AudioChoice
import com.splitandmerge.mkvslice.domain.defaulttracks.RowState
import com.splitandmerge.mkvslice.domain.defaulttracks.SubChoice
import com.splitandmerge.mkvslice.domain.defaulttracks.model.EditSpec
import com.splitandmerge.mkvslice.domain.defaulttracks.model.TrackInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackWordsTest {

    private fun track(number: Long, language: String, isDefault: Boolean = false, isForced: Boolean = false, codec: String = "A_AAC", title: String? = null) =
        TrackInfo(number, 2, language, if (isDefault) 1 else 0, if (isForced) 1 else 0, title, codec, 0L, null, null, 0L, emptyList())

    private val film = FileRowState(
        "uri", "film.mkv", 100L, true,
        audioTracks = listOf(track(1, "jpn", isDefault = true), track(2, "eng", title = "Commentary")),
        subtitleTracks = listOf(track(3, "eng", codec = "S_TEXT/UTF8"), track(4, "eng", isForced = true, codec = "S_HDMV/PGS"))
    )

    @Test
    fun `a track is told by its language, how it is stored and its own title`() {
        assertEquals("Japanese · AAC", trackTitle(film.audioTracks[0]))
        assertEquals("track 1 · now the default", trackDetails(film.audioTracks[0]))
        assertEquals("Commentary · track 2", trackDetails(film.audioTracks[1]))
        assertEquals("English · pictures", trackTitle(film.subtitleTracks[1]))
        assertEquals("track 4 · forced", trackDetails(film.subtitleTracks[1]))
        assertEquals("Unknown language · Vorbis".uppercase(), trackTitle(track(1, "und", codec = "A_VORBIS")).uppercase())
    }

    @Test
    fun `a row says what plays first after the change`() {
        val chosen = film.copy(chosenSpec = EditSpec(2, 4, true))
        assertEquals("English", audioWord(chosen))
        assertEquals("English, track 4, forced", subtitleWord(chosen))
        assertEquals("Off", subtitleWord(film.copy(chosenSpec = EditSpec(1, null, false))))
    }

    @Test
    fun `without a choice a row says what plays first now`() {
        assertEquals("Japanese", audioWord(film))
        assertEquals("English, track 3", subtitleWord(film))
        assertNull(subtitleWord(film.copy(subtitleTracks = emptyList())))
        assertEquals("track 7", audioWord(film.copy(audioTracks = listOf(track(7, "und")))))
    }

    @Test
    fun `every state of a file has its word`() {
        fun word(status: String, reason: String = "", match: RowState? = null) =
            stateOf(film.copy(status = status, reason = reason, matchState = match)).first
        assertEquals("Will change", word("WILL_CHANGE"))
        assertEquals("No change", word("UNCHANGED"))
        assertEquals("Reading", word("SCAN"))
        assertEquals("Ready", word("PENDING"))
        assertEquals("Changed", word("DONE"))
        assertEquals("Not MKV", word("SKIPPED", "not-mkv"))
        assertEquals("Skipped", word("SKIPPED", "read-failed"))
        assertEquals("Failed", word("FAILED"))
        assertEquals("Needs a look", word("NEEDS_MANUAL_REVIEW"))
        assertEquals("Needs a look", word("SKIPPED", "no kor subtitle", RowState.PARTIAL_NEEDS_REVIEW))
    }

    @Test
    fun `the editor starts with the draft, then with what is chosen`() {
        val draft = TrackDraft(AudioChoice.Track(2), SubChoice.NoneSub, false)
        val chosen = film.copy(chosenSpec = EditSpec(1, 3, true))
        assertEquals(draft, startingChoice(chosen, draft))
        assertEquals(TrackDraft(AudioChoice.Track(1), SubChoice.Track(3), true), startingChoice(chosen, null))
        assertEquals(TrackDraft(AudioChoice.Track(1), SubChoice.NoneSub, false), startingChoice(film.copy(chosenSpec = EditSpec(1, null, false)), null))
        assertEquals(TrackDraft(AudioChoice.KeepCurrent, SubChoice.KeepCurrent, false), startingChoice(film, null))
    }

    @Test
    fun `the end counts every kind of file`() {
        val all = DefaultTracksSummary(2, 1, 1, 2, 1, 3, emptyList())
        assertEquals("1 needed no change · 1 skipped · 2 failed · 1 needs a look · 3 are not MKV files", restText(all))
        assertEquals("", restText(DefaultTracksSummary(2, 0, 0, 0, 0, 0, emptyList())))
    }
}

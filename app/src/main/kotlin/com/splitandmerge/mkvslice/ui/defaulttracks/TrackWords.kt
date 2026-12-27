package com.splitandmerge.mkvslice.ui.defaulttracks

import com.splitandmerge.mkvslice.domain.defaulttracks.AudioChoice
import com.splitandmerge.mkvslice.domain.defaulttracks.RowState
import com.splitandmerge.mkvslice.domain.defaulttracks.SubChoice
import com.splitandmerge.mkvslice.domain.defaulttracks.model.TrackInfo
import com.splitandmerge.mkvslice.domain.tracks.TrackChoice
import com.splitandmerge.mkvslice.ui.components.Tone
import java.util.Locale

// The words for the tracks of a file and for what happens to it

/** "Japanese · AAC" */
internal fun trackTitle(track: TrackInfo): String =
    listOf(TrackChoice.languageName(track.language) ?: "Unknown language", codecOf(track.codec)).filter { it.isNotBlank() }.joinToString(" · ")

/** "Director's commentary · track 2 · now the default · forced". The title tells two tracks in one language apart. */
internal fun trackDetails(track: TrackInfo): String = listOfNotNull(
    track.name?.trim()?.ifEmpty { null },
    "track ${track.trackNumber}",
    "now the default".takeIf { track.flagDefault == 1 },
    "forced".takeIf { track.flagForced == 1 }
).joinToString(" · ")

/** The names that MKV files use for how a track is stored, in words. */
internal fun codecOf(codec: String): String {
    val id = codec.uppercase(Locale.ENGLISH)
    return when {
        id.startsWith("A_AAC") -> "AAC"
        id.startsWith("A_EAC3") -> "E-AC3"
        id.startsWith("A_AC3") -> "AC3"
        id.startsWith("A_DTS") -> "DTS"
        id.startsWith("A_TRUEHD") -> "TrueHD"
        id.startsWith("A_MPEG/L3") -> "MP3"
        id.startsWith("A_MPEG/L2") -> "MP2"
        id.startsWith("A_PCM") -> "PCM"
        id.startsWith("S_TEXT/ASS") || id.startsWith("S_TEXT/SSA") || id == "S_ASS" || id == "S_SSA" -> "styled text"
        id.startsWith("S_TEXT") -> "text"
        id.startsWith("S_HDMV") || id.startsWith("S_VOBSUB") || id.startsWith("S_DVBSUB") -> "pictures"
        else -> id.removePrefix("A_").removePrefix("S_")
    }
}

/** What plays first in a file once the changes are made: "English", or "English, track 3" where that isn't enough. */
internal fun audioWord(file: FileRowState): String? {
    val spec = file.chosenSpec
    val track = if (spec != null) {
        file.audioTracks.find { it.trackNumber == spec.defaultAudioTrackNumber }
    } else {
        file.audioTracks.find { it.flagDefault == 1 } ?: file.audioTracks.firstOrNull()
    }
    return when {
        track != null -> wordFor(track, file.audioTracks)
        spec != null && file.audioTracks.isNotEmpty() -> "track ${spec.defaultAudioTrackNumber}"
        else -> null
    }
}

/** The same for subtitles: "Off", "English" or "English, forced". */
internal fun subtitleWord(file: FileRowState): String? {
    val spec = file.chosenSpec
    if (spec != null) {
        val number = spec.defaultSubtitleTrackNumber ?: return "Off"
        val word = file.subtitleTracks.find { it.trackNumber == number }?.let { wordFor(it, file.subtitleTracks) } ?: "track $number"
        return if (spec.forcedSubtitle) "$word, forced" else word
    }
    val track = file.subtitleTracks.find { it.flagDefault == 1 } ?: file.subtitleTracks.firstOrNull() ?: return null
    return wordFor(track, file.subtitleTracks) + if (track.flagForced == 1) ", forced" else ""
}

private fun wordFor(track: TrackInfo, all: List<TrackInfo>): String {
    val language = TrackChoice.languageName(track.language)
    return when {
        language == null -> "track ${track.trackNumber}"
        all.count { TrackChoice.languageName(it.language) == language } > 1 -> "$language, track ${track.trackNumber}"
        else -> language
    }
}

/** What happens to a file of the list, in a word or two. */
internal fun stateOf(file: FileRowState): Pair<String, Tone> = when {
    file.matchState == RowState.PARTIAL_NEEDS_REVIEW -> "Needs a look" to Tone.WARNING
    file.status == "WILL_CHANGE" -> "Will change" to Tone.MAIN
    file.status == "UNCHANGED" -> "No change" to Tone.STRONG
    file.status == "SCAN" -> "Reading" to Tone.STRONG
    file.status == "PENDING" -> "Ready" to Tone.STRONG
    file.status == "DONE" -> "Changed" to Tone.MAIN
    file.status == "SKIPPED" -> (if (file.reason == "not-mkv") "Not MKV" else "Skipped") to Tone.ERROR
    file.status == "FAILED" -> "Failed" to Tone.ERROR
    file.status == "PARTIAL" || file.status == "NEEDS_MANUAL_REVIEW" -> "Needs a look" to Tone.ERROR
    else -> file.status to Tone.STRONG
}

/** What the editor of a file starts with: what was left there unsaved, else what is chosen for the file. */
internal fun startingChoice(file: FileRowState, draft: TrackDraft?): TrackDraft {
    if (draft != null) return draft
    val spec = file.chosenSpec
    return TrackDraft(
        audioChoice = file.audioChoice ?: spec?.let { AudioChoice.Track(it.defaultAudioTrackNumber) } ?: AudioChoice.KeepCurrent,
        subChoice = file.subChoice
            ?: spec?.let { chosen -> chosen.defaultSubtitleTrackNumber?.let { SubChoice.Track(it) } ?: SubChoice.NoneSub }
            ?: SubChoice.KeepCurrent,
        forcedSubtitle = spec?.forcedSubtitle ?: false
    )
}

internal fun filesWord(count: Int): String = if (count == 1) "1 file" else "$count files"

/** Everything but the changed files: "1 needed no change · 1 failed". */
internal fun restText(summary: DefaultTracksSummary): String = listOfNotNull(
    "${summary.alreadyRight} needed no change".takeIf { summary.alreadyRight > 0 },
    "${summary.skipped} skipped".takeIf { summary.skipped > 0 },
    "${summary.failed} failed".takeIf { summary.failed > 0 },
    (if (summary.needsALook == 1) "1 needs a look" else "${summary.needsALook} need a look").takeIf { summary.needsALook > 0 },
    (if (summary.notMkv == 1) "1 is not an MKV file" else "${summary.notMkv} are not MKV files").takeIf { summary.notMkv > 0 }
).joinToString(" · ")

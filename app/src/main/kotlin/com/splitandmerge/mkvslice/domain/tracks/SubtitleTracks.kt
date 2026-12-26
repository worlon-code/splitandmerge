package com.splitandmerge.mkvslice.domain.tracks

import com.splitandmerge.mkvslice.engine.StreamInfo

/** What an MKV file can and can't hold in the way of subtitles. */
object SubtitleTracks {

    /** MP4's own subtitle format. MKV has no place for it, but its text fits in SubRip. */
    private const val MP4_TEXT = "mov_text"

    private val HELD_BY_MKV = setOf(
        "subrip", "srt", "text", "ass", "ssa", "webvtt",
        "dvd_subtitle", "dvb_subtitle", "hdmv_pgs_subtitle", "hdmv_text_subtitle", "arib_caption"
    )

    /** Throws with a message for the user when a track in [streams] can't be kept. */
    fun requireSupported(streams: List<StreamInfo>) {
        val unsupported = streams.firstOrNull {
            it.codecType == "subtitle" && it.codecName != MP4_TEXT && it.codecName !in HELD_BY_MKV
        } ?: return
        val format = unsupported.codecName.ifBlank { "unknown" }
        throw UnsupportedSubtitleException(
            "This video has subtitles in a format that MKV files can't hold ($format), so it can't be " +
                "split or merged track by track. You can leave them out of a split. Byte split keeps the file exactly as it is and works " +
                "with any format."
        )
    }

    fun isConverted(stream: StreamInfo): Boolean = stream.codecName == MP4_TEXT

    /**
     * Turns MP4 subtitles into SubRip. [streams] are the output's tracks in order. Nothing else is
     * converted, and these come after "-c copy".
     */
    fun conversionArguments(streams: List<StreamInfo>): List<String> = buildList {
        streams.filter { it.codecType == "subtitle" }.forEachIndexed { i, stream ->
            if (isConverted(stream)) {
                add("-c:s:$i"); add("subrip")
            }
        }
    }
}

class UnsupportedSubtitleException(message: String) : Exception(message)

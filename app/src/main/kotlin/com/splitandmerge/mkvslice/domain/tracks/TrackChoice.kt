package com.splitandmerge.mkvslice.domain.tracks

import com.splitandmerge.mkvslice.domain.defaulttracks.LanguageNormaliser
import com.splitandmerge.mkvslice.engine.StreamInfo
import java.util.Locale

/** An audio or subtitle track that the user can keep or leave out. [index] is its place in the file. */
data class TrackOption(val index: Int, val isAudio: Boolean, val name: String, val details: String)

/** Which tracks of a video go into the parts. A job saves the ones to leave out, as "2,5". */
object TrackChoice {

    /** The tracks to choose from. The picture, covers, fonts and chapters are always kept. */
    fun options(streams: List<StreamInfo>): List<TrackOption> {
        val seen = mutableMapOf<String, Int>()
        return streams.filter(::canLeaveOut).map { stream ->
            val isAudio = stream.codecType == "audio"
            val number = (seen[stream.codecType] ?: 0) + 1
            seen[stream.codecType] = number
            val names = listOfNotNull(languageName(stream.language), stream.title?.trim()?.ifEmpty { null })
            TrackOption(
                index = stream.index,
                isAudio = isAudio,
                name = names.distinctBy { it.lowercase() }.joinToString(" · ")
                    .ifEmpty { if (isAudio) "Audio $number" else "Subtitle $number" },
                details = listOfNotNull(
                    codecName(stream.codecName),
                    stream.channels?.let(::channelsText),
                    "forced".takeIf { stream.disposition["forced"] == 1 },
                    "default".takeIf { stream.disposition["default"] == 1 }
                ).joinToString(", ")
            )
        }
    }

    /** Null when every track is kept. */
    fun save(leftOut: Set<Int>): String? = leftOut.sorted().joinToString(",").ifEmpty { null }

    /** The tracks of [streams] that a job made with [saved] leaves out. */
    fun leftOut(saved: String?, streams: List<StreamInfo>): Set<Int> {
        val chosen = saved.orEmpty().split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
        // Never the picture, even if the file has been replaced since
        return streams.filter { it.index in chosen && canLeaveOut(it) }.map { it.index }.toSet()
    }

    private fun canLeaveOut(stream: StreamInfo) = stream.codecType == "audio" || stream.codecType == "subtitle"

    internal fun languageName(code: String?): String? {
        val language = LanguageNormaliser.normalizeLang(code)
        if (language == "und") return null
        // Names are looked up by the two-letter code, where a language has one
        val short = Locale.getISOLanguages().firstOrNull { Locale(it).isO3Language == language } ?: language
        val name = Locale(short).getDisplayLanguage(Locale.ENGLISH)
        return name.ifEmpty { language }.replaceFirstChar { it.uppercase(Locale.ENGLISH) }
    }

    private fun codecName(codec: String): String = when (codec) {
        "subrip", "srt", "mov_text", "text" -> "Text"
        "ass", "ssa" -> "Styled text"
        "hdmv_pgs_subtitle", "dvd_subtitle", "dvb_subtitle" -> "Pictures"
        "eac3" -> "E-AC3"
        else -> codec.uppercase(Locale.ENGLISH)
    }

    internal fun channelsText(channels: Int): String = when (channels) {
        1 -> "mono"
        2 -> "stereo"
        6 -> "5.1"
        8 -> "7.1"
        else -> "$channels channels"
    }
}

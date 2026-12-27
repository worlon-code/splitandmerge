package com.splitandmerge.mkvslice.ui.filedetails

import com.splitandmerge.mkvslice.domain.tracks.TrackChoice
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import com.splitandmerge.mkvslice.util.format.formatFileSize
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// The words for what is in a video

/** "14.20 GB · 2:11:04 · 1080p HEVC · 2 audio · 3 subtitles" */
internal fun videoLine(video: ProbeResult): String {
    val picture = video.streams.firstOrNull { it.codecType == "video" && !it.isCover }
    val audio = video.streams.count { it.codecType == "audio" }
    val subtitles = video.streams.count { it.codecType == "subtitle" }
    return listOfNotNull(
        formatFileSize(video.format.sizeBytes).takeIf { video.format.sizeBytes > 0 },
        clock(video.format.durationSeconds).takeIf { video.format.durationSeconds > 0 },
        picture?.let { listOfNotNull(heightName(it.width, it.height), codecWord(it.codecName)).joinToString(" ") },
        "$audio audio".takeIf { audio > 0 },
        (if (subtitles == 1) "1 subtitle" else "$subtitles subtitles").takeIf { subtitles > 0 }
    ).joinToString(" · ")
}

/** 7864 seconds are "2:11:04", and 65 are "1:05". */
internal fun clock(seconds: Double): String {
    val all = seconds.toLong().coerceAtLeast(0)
    return if (all >= 3600) {
        String.format(Locale.US, "%d:%02d:%02d", all / 3600, all / 60 % 60, all % 60)
    } else {
        String.format(Locale.US, "%d:%02d", all / 60, all % 60)
    }
}

/** "1080p", also for a wide film of 1920 x 800 and for a phone video that stands upright. */
internal fun heightName(width: Int?, height: Int?): String? {
    if (width == null || height == null || width <= 0 || height <= 0) return null
    val wide = maxOf(width, height)
    val low = minOf(width, height)
    return when {
        wide >= 7600 || low >= 4300 -> "8K"
        wide >= 3800 || low >= 2100 -> "4K"
        wide >= 2500 || low >= 1400 -> "1440p"
        wide >= 1900 || low >= 1060 -> "1080p"
        wide >= 1260 || low >= 700 -> "720p"
        else -> "${low}p"
    }
}

internal fun containerWord(format: String, filename: String): String = when {
    "matroska" in format -> if (filename.endsWith(".webm", ignoreCase = true)) "WebM" else "MKV"
    "mp4" in format -> if (filename.endsWith(".mov", ignoreCase = true)) "MOV" else "MP4"
    format == "mpegts" -> "TS"
    else -> format.substringBefore(',').uppercase(Locale.ENGLISH)
}

internal fun codecWord(codec: String): String = when (codec.lowercase(Locale.ENGLISH)) {
    "h264" -> "H.264"
    "mpeg2video" -> "MPEG-2"
    "mpeg4" -> "MPEG-4"
    "eac3" -> "E-AC3"
    "subrip", "srt" -> "Text (SRT)"
    "mov_text" -> "Text (MP4)"
    "ass", "ssa" -> "Styled text (ASS)"
    "hdmv_pgs_subtitle" -> "Pictures (PGS)"
    "dvd_subtitle" -> "Pictures (DVD)"
    "dvb_subtitle" -> "Pictures (DVB)"
    else -> codec.uppercase(Locale.ENGLISH)
}

private fun framesWord(rate: Double): String {
    val whole = rate.roundToInt()
    return if (abs(rate - whole) < 0.005) "$whole fps" else String.format(Locale.US, "%.2f fps", rate)
}

/** One row of the page about a video. */
internal fun trackOf(stream: StreamInfo): MediaStream {
    val type = if (stream.isCover) "Cover" else stream.codecType.replaceFirstChar { it.uppercase() }
    val codec = codecWord(stream.codecName)
    val picture = if (stream.width != null && stream.height != null) "${stream.width}×${stream.height}" else null
    val language = TrackChoice.languageName(stream.language)
    val title = stream.title?.trim()?.ifEmpty { null }
    val name = when (type) {
        "Video" -> listOfNotNull(codec, picture)
        "Cover" -> listOf("Cover picture")
        "Attachment" -> listOf(stream.attachmentName ?: "Attached file")
        else -> listOfNotNull(language ?: "Unknown language", title)
    }
    val details = listOfNotNull(
        codec.takeIf { type != "Video" && stream.codecName.isNotBlank() },
        picture.takeIf { type == "Cover" },
        stream.attachmentMimeType.takeIf { type == "Attachment" },
        stream.channels?.let(TrackChoice::channelsText),
        stream.profile?.ifBlank { null },
        stream.frameRate?.takeIf { type == "Video" && it > 0 }?.let(::framesWord),
        language.takeIf { type == "Video" },
        title.takeIf { type == "Video" },
        "track ${stream.index}"
    )
    return MediaStream(
        index = stream.index,
        type = type,
        codec = stream.codecName,
        name = name.distinctBy { it.lowercase() }.joinToString(" · "),
        details = details.joinToString(" · "),
        isDefault = stream.disposition["default"] == 1,
        isForced = stream.disposition["forced"] == 1
    )
}

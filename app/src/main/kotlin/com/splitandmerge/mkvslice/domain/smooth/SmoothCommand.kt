package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.domain.tracks.AttachedFile
import com.splitandmerge.mkvslice.domain.tracks.AttachedFiles
import com.splitandmerge.mkvslice.domain.tracks.SubtitleTracks
import com.splitandmerge.mkvslice.engine.StreamInfo
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

/** The phone's own video encoders, as FFmpeg calls them. */
enum class SmoothCodec(val encoder: String, val mimeType: String) {
    H264("h264_mediacodec", "video/avc"),
    HEVC("hevc_mediacodec", "video/hevc")
}

/**
 * Re-encodes a video's picture with a keyframe every second, so that a player can jump anywhere.
 * This is the only place in the app that re-encodes. Everything but the picture is copied.
 */
object SmoothCommand {

    /** The shortest distance the phone's encoder takes: Android counts it in whole seconds. */
    const val KEYFRAME_SECONDS = 1

    /** A piece of a video, both in seconds. */
    data class Part(val start: Double, val length: Int)

    /**
     * The first of two steps. An MKV file needs the encoder's settings before the first picture, and
     * FFmpeg gets them by encoding a test picture first. Android's encoder can hang after that. A
     * transport stream doesn't ask for it, so the picture goes into one of those, and [join] puts it
     * together with the rest.
     *
     * [decoder] is FFmpeg's name of the decoder to use, or null to let it choose. A [part] is for a trial:
     * only that piece is encoded.
     */
    fun encodePicture(
        source: String,
        output: String,
        streams: List<StreamInfo>,
        codec: SmoothCodec,
        videoBitsPerSecond: Long,
        decoder: String? = null,
        profile: String? = null,
        part: Part? = null
    ): List<String> = buildList {
        add("-hide_banner"); add("-y")
        // By the track's own number, because a cover picture can come first
        decoder?.let { add("-c:${mainVideo(streams).index}"); add(it) }
        if (part == null) {
            add("-copyts")
        } else {
            add("-ss"); add("%.3f".format(Locale.ROOT, part.start))
            add("-t"); add(part.length.toString())
        }
        add("-i"); add(source)
        add("-map"); add("0:${mainVideo(streams).index}")
        addAll(picture(streams, codec, videoBitsPerSecond, profile))
        add("-muxdelay"); add("0")
        add("-muxpreload"); add("0")
        add("-f"); add("mpegts")
        add(output)
    }

    /** Puts the [picture] made by [encodePicture] in the place of the one in [source]. */
    fun join(
        picture: String, source: String, output: String, streams: List<StreamInfo>, covers: List<AttachedFile> = emptyList()
    ): List<String> = buildList {
        val video = mainVideo(streams)
        add("-hide_banner"); add("-y")
        // Broadcast recordings can hold tracks that FFmpeg has no name for
        add("-ignore_unknown")
        add("-copyts")
        add("-i"); add(picture)
        add("-i"); add(source)
        add("-map"); add("0:v:0")
        add("-map"); add("1")
        // Matroska can't hold data tracks, and a cover is attached as a file
        add("-map"); add("-1:d?")
        streams.filter { it.isCover }.forEach { add("-map"); add("-1:${it.index}") }
        add("-map"); add("-1:${video.index}")
        add("-c"); add("copy")
        addAll(SubtitleTracks.conversionArguments(streams))
        add("-map_metadata"); add("1")
        // Naming where one track's details come from would make FFmpeg forget those of all the others
        video.language?.let { add("-metadata:s:v:0"); add("language=$it") }
        video.title?.let { add("-metadata:s:v:0"); add("title=$it") }
        if (video.disposition["default"] == 1) { add("-disposition:v:0"); add("default") }
        add("-map_chapters"); add("1")
        shape(video)?.let { add("-aspect:v:0"); add(it) }
        // A recording can start hours into the day. Players show such a file as hours long
        val start = startOf(streams)
        if (start > LATE_START_SECONDS) { add("-output_ts_offset"); add("-%.3f".format(Locale.ROOT, start)) }
        addAll(AttachedFiles.attachArguments(covers, existing = streams.count { it.codecType == "attachment" }))
        add("-f"); add("matroska")
        add(output)
    }

    /**
     * Copies the first moment of everything but the picture, to nowhere. When an MKV file can't hold one of
     * the tracks, this says so at once, and not after hours of encoding.
     */
    fun tryTheOtherTracks(source: String, output: String, streams: List<StreamInfo>): List<String> = buildList {
        add("-hide_banner"); add("-y")
        add("-ignore_unknown")
        add("-t"); add("1")
        add("-i"); add(source)
        add("-map"); add("0")
        add("-map"); add("-0:v?")
        add("-map"); add("-0:d?")
        add("-c"); add("copy")
        addAll(SubtitleTracks.conversionArguments(streams))
        add("-t"); add("1")
        add("-f"); add("matroska")
        add(output)
    }

    /** The first real picture track. A cover is a picture too, and it can come first. */
    fun mainVideo(streams: List<StreamInfo>): StreamInfo = streams.first { it.codecType == "video" && !it.isCover }

    /** The time at which the first track starts, in seconds, or 0 when that is close enough to it. */
    fun startOf(streams: List<StreamInfo>): Double =
        streams.filter { it.codecType == "video" && !it.isCover || it.codecType == "audio" }.mapNotNull { it.startTime }.minOrNull() ?: 0.0

    /** Turned by a quarter, a wide picture becomes a tall one. FFmpeg has turned it for good by then. */
    private fun shape(video: StreamInfo): String? = video.displayAspect?.let {
        if (video.rotation % 180 == 0) it else it.split(":").reversed().joinToString(":")
    }

    private fun picture(
        streams: List<StreamInfo>, codec: SmoothCodec, bitsPerSecond: Long, profile: String?
    ): List<String> = buildList {
        add("-c:v"); add(codec.encoder)
        profile?.let { add("-profile:v"); add(it) }
        add("-b:v"); add(bitsPerSecond.toString())
        // FFmpeg divides this by the rate that it tells the encoder, and asks for a keyframe after so many seconds
        val rate = rateToldToEncoder(mainVideo(streams))
        add("-g"); add((ceil(rate ?: DEFAULT_RATE).toInt() * KEYFRAME_SECONDS).toString())
        if (rate == null) { add("-vf"); add("setpts=PTS:strip_fps=1") }
        // Android's encoder gives no decoding times for B-frames
        add("-bf"); add("0")
        add("-pix_fmt"); add("nv12")
        // Every picture keeps its own time, also in videos whose frame rate changes
        add("-fps_mode"); add("passthrough")
        // -1 is the source's own clock. Newer FFmpeg calls it "demux", which the app's FFmpeg does not know
        add("-enc_time_base"); add("-1")
    }

    /**
     * The frame rate that FFmpeg tells the encoder: the one it worked out from the times of the pictures.
     * Null when that can't be true, because an encoder that counts pictures would then put the keyframes far
     * apart. The rate in the file's own header can be wrong too, so it only counts when a video can have it.
     */
    internal fun rateToldToEncoder(video: StreamInfo): Double? {
        val told = video.measuredFrameRate?.takeIf { it in POSSIBLE_RATES } ?: return null
        val stored = video.frameRate?.takeIf { it in POSSIBLE_RATES } ?: return told
        return told.takeIf { abs(1 - stored / told) <= 0.1 }
    }

    private const val LATE_START_SECONDS = 1.0

    private val POSSIBLE_RATES = 1.0..240.0

    /** What FFmpeg tells the encoder when it knows no frame rate. */
    private const val DEFAULT_RATE = 30.0
}

package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.domain.tracks.AttachedFile
import com.splitandmerge.mkvslice.domain.tracks.AttachedFiles
import com.splitandmerge.mkvslice.domain.tracks.SubtitleTracks
import com.splitandmerge.mkvslice.engine.StreamInfo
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

    /** [decoder] is one of FFmpeg's names for the phone's decoders, or null to use FFmpeg's own. */
    fun build(
        source: String,
        output: String,
        streams: List<StreamInfo>,
        codec: SmoothCodec,
        videoBitsPerSecond: Long,
        decoder: String? = null,
        profile: String? = null,
        covers: List<AttachedFile> = emptyList()
    ): List<String> = buildList {
        add("-hide_banner"); add("-y")
        decoder?.let { add("-c:v:0"); add(it) }
        add("-i"); add(source)
        addAll(tracks(input = 0, streams))
        addAll(picture(streams, codec, videoBitsPerSecond, profile))
        addAll(ending(output, streams, covers, input = 0))
    }

    /**
     * The same in two steps, for encoders that can't take [build]. An MKV file needs the encoder's
     * settings before the first picture, and FFmpeg gets them by encoding a test picture first. Some
     * encoders never answer after that. A transport stream doesn't ask for it, so the picture goes
     * into one of those, and [join] puts it together with the rest.
     */
    fun encodePicture(
        source: String,
        output: String,
        streams: List<StreamInfo>,
        codec: SmoothCodec,
        videoBitsPerSecond: Long,
        decoder: String? = null,
        profile: String? = null
    ): List<String> = buildList {
        add("-hide_banner"); add("-y")
        decoder?.let { add("-c:v:0"); add(it) }
        add("-copyts")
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
        add("-hide_banner"); add("-y")
        add("-copyts")
        add("-i"); add(picture)
        add("-i"); add(source)
        add("-map"); add("0:v:0")
        addAll(tracks(input = 1, streams))
        add("-map"); add("-1:${mainVideo(streams).index}")
        add("-map_metadata:s:v:0"); add("1:s:v:0")
        addAll(ending(output, streams, covers, input = 1))
    }

    private fun mainVideo(streams: List<StreamInfo>) = streams.first { it.codecType == "video" && !it.isCover }

    private fun tracks(input: Int, streams: List<StreamInfo>): List<String> = buildList {
        add("-map"); add("$input")
        // Matroska can't hold data tracks, and a cover is attached as a file
        add("-map"); add("-$input:d?")
        streams.filter { it.isCover }.forEach { add("-map"); add("-$input:${it.index}") }
        add("-c"); add("copy")
        addAll(SubtitleTracks.conversionArguments(streams))
    }

    private fun picture(
        streams: List<StreamInfo>, codec: SmoothCodec, bitsPerSecond: Long, profile: String?
    ): List<String> = buildList {
        add("-c:v"); add(codec.encoder)
        profile?.let { add("-profile:v"); add(it) }
        add("-b:v"); add(bitsPerSecond.toString())
        add("-g"); add((ceil(mainVideo(streams).frameRate ?: DEFAULT_RATE).toInt() * KEYFRAME_SECONDS).toString())
        // Android's encoder gives no decoding times for B-frames
        add("-bf"); add("0")
        add("-pix_fmt"); add("nv12")
        // Every picture keeps its own time, also in videos whose frame rate changes
        add("-fps_mode"); add("passthrough")
        // -1 is the source's own clock. Newer FFmpeg calls it "demux", which the app's FFmpeg does not know
        add("-enc_time_base"); add("-1")
    }

    private fun ending(
        output: String, streams: List<StreamInfo>, covers: List<AttachedFile>, input: Int
    ): List<String> = buildList {
        add("-map_metadata"); add("$input")
        add("-map_chapters"); add("$input")
        addAll(AttachedFiles.attachArguments(covers, existing = streams.count { it.codecType == "attachment" }))
        add("-f"); add("matroska")
        add(output)
    }

    private const val DEFAULT_RATE = 30.0
}

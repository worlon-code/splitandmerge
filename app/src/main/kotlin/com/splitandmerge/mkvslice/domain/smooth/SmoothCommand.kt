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
        val video = streams.first { it.codecType == "video" && !it.isCover }
        add("-hide_banner"); add("-y")
        decoder?.let { add("-c:v:0"); add(it) }
        add("-i"); add(source)
        add("-map"); add("0")
        // Matroska can't hold data tracks, and a cover is attached as a file
        add("-map"); add("-0:d?")
        streams.filter { it.isCover }.forEach { add("-map"); add("-0:${it.index}") }
        add("-c"); add("copy")
        addAll(SubtitleTracks.conversionArguments(streams))

        add("-c:v"); add(codec.encoder)
        profile?.let { add("-profile:v"); add(it) }
        add("-b:v"); add(videoBitsPerSecond.toString())
        add("-g"); add((ceil(video.frameRate ?: DEFAULT_RATE).toInt() * KEYFRAME_SECONDS).toString())
        // Android's encoder gives no decoding times for B-frames
        add("-bf"); add("0")
        add("-pix_fmt"); add("nv12")
        // Every picture keeps its own time, also in videos whose frame rate changes
        add("-fps_mode"); add("passthrough")
        add("-enc_time_base"); add("demux")

        add("-map_metadata"); add("0")
        add("-map_chapters"); add("0")
        addAll(AttachedFiles.attachArguments(covers, existing = streams.count { it.codecType == "attachment" }))
        add("-f"); add("matroska")
        add(output)
    }

    private const val DEFAULT_RATE = 30.0
}

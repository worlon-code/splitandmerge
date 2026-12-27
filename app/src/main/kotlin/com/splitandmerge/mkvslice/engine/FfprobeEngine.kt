package com.splitandmerge.mkvslice.engine

import kotlinx.serialization.Serializable

@Serializable
data class StreamInfo(
    val index: Int,
    val codecType: String,      // "video", "audio", "subtitle", "attachment"
    val codecName: String,
    val profile: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val channels: Int? = null,
    val sampleRate: String? = null,
    val language: String? = null,
    val title: String? = null,
    val disposition: Map<String, Int> = emptyMap(),
    /** Time of the first packet, in seconds, as stored in the file. */
    val startTime: Double? = null,
    /** Time at which the track ends, in seconds, as stored in the file. Null if the file doesn't say. */
    val endTime: Double? = null,
    /** Attached files only: their name and type, for example "font.ttf" and "font/ttf". */
    val attachmentName: String? = null,
    val attachmentMimeType: String? = null,
    /** Pictures per second, for video tracks. Null if the file doesn't say. */
    val frameRate: Double? = null,
    /** [frameRate] is often what the file says. This one is what the times of its first pictures say. */
    val measuredFrameRate: Double? = null,
    /** How the pictures are stored, for example "yuv420p" or "yuv420p10le". */
    val pixelFormat: String? = null,
    /** Bits per second of this track alone. Null if the file doesn't say. */
    val bitRate: Long? = null,
    /** How brightness is stored: "smpte2084" and "arib-std-b67" are the two kinds of HDR. */
    val colorTransfer: String? = null,
    /** "progressive", or "tt", "bb", "tb" and "bt" for interlaced pictures. */
    val fieldOrder: String? = null,
    /** The shape in which the picture is shown, for example "16:9", if it isn't that of its pixels. */
    val displayAspect: String? = null,
    /** How far a player turns the picture, in degrees. Only [FfprobeEngine.probeForEncoding] knows it, and the next two. */
    val rotation: Int = 0,
    val isDolbyVision: Boolean = false,
    /** Two pictures in one, one for each eye. */
    val isStereo3d: Boolean = false
) {
    /** A cover picture. FFmpeg reports it as a video track, and it must not be handled as one. */
    val isCover: Boolean get() = codecType == "video" && disposition["attached_pic"] == 1
}

@Serializable
data class ChapterInfo(
    val startSeconds: Double,
    val endSeconds: Double,
    val title: String? = null
)

@Serializable
data class FormatInfo(
    val filename: String,
    val nbStreams: Int,
    val formatName: String,
    val durationSeconds: Double,
    val sizeBytes: Long,
    val bitRate: Long,
    /** Earliest time of any track, in seconds. */
    val startTime: Double = 0.0,
    /** The file's own tags, such as its title. */
    val tags: Map<String, String> = emptyMap()
)

@Serializable
data class ProbeResult(
    val format: FormatInfo,
    val streams: List<StreamInfo>,
    val chapters: List<ChapterInfo> = emptyList()
)

/**
 * A picture that starts a new part. [position] is where it is in the file, in bytes, if that is known.
 * [isNeededBefore] is false when no picture that is shown before this one can need it.
 */
data class Keyframe(val time: Double, val position: Long? = null, val isNeededBefore: Boolean = true)

interface FfprobeEngine {
    suspend fun probe(uri: String): ProbeResult
    /** The same and whether the picture is turned, Dolby Vision or 3D, for which the file is opened a second time. */
    suspend fun probeForEncoding(uri: String): ProbeResult = probe(uri)
    /** The places at which the video can be cut, in order of time. */
    suspend fun keyframes(uri: String): List<Keyframe>
    /** Only those in the given spans of seconds, which reads much less of a large file. */
    suspend fun keyframesWithin(uri: String, spans: List<ClosedFloatingPointRange<Double>>): List<Keyframe> = keyframes(uri)
}

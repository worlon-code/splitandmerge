package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.domain.tracks.SubtitleTracks
import com.splitandmerge.mkvslice.domain.tracks.UnsupportedSubtitleException
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo

/** Tells which videos the phone's encoder would spoil or can't take. Those are left as they are. */
object SmoothCheck {

    /**
     * Why the video can't be re-encoded here, in words for the user. Null when it can. The [decoder] is the
     * phone's own one for this video, where it needs that.
     */
    fun problem(probe: ProbeResult, encoders: List<PhoneEncoder>, decoder: PhoneDecoder? = null): String? {
        val video = probe.streams.firstOrNull { it.codecType == "video" && !it.isCover }
            ?: return "It has no picture, only sound."
        return when {
            probe.format.durationSeconds <= 0 -> "The file doesn't say how long it is."
            video.codecName in UNKNOWN -> "Its picture is in a format that the app doesn't know."
            video.codecName in UNREADABLE -> "Its picture is in a format that the app can't read (${video.codecName})."
            video.isDolbyVision -> "It is in Dolby Vision, and its colours would be lost."
            video.colorTransfer in HDR -> "It is in HDR, and its colours would be lost."
            !isEightBit(video.pixelFormat) -> "Its colours are finer than the phone's encoder can make (10 bit or more)."
            video.isStereo3d -> "It is in 3D."
            video.fieldOrder in INTERLACED -> "Its pictures are interlaced, as in old TV recordings."
            isOdd(video) -> "Its picture has an odd size (${video.width} x ${video.height})."
            // Dolby Vision, HDR and 10 bit come first: another phone would not help with those
            PhoneDecoder.isNeededFor(video) && decoder == null -> "Its picture is in AV1, and this phone can't read that."
            decoder != null && !decoder.canTake(video) ->
                "Its picture is in AV1 and too large for this phone to read (${video.width} x ${video.height})."
            encoders.isEmpty() -> "This phone has no encoder for video."
            EncoderChoice.ways(probe, SmoothSize.SAME, encoders).isEmpty() ->
                "Its picture is too large or too small for this phone's encoder (${video.width} x ${video.height})."
            else -> trackProblem(probe.streams)
        }
    }

    private fun PhoneDecoder.canTake(video: StreamInfo) = takes(video.width ?: 0, video.height ?: 0, fits)

    private fun trackProblem(streams: List<StreamInfo>): String? {
        streams.firstOrNull { it.codecType == "audio" && it.codecName in SOUND_MKV_CANNOT_HOLD }?.let {
            return "MKV files can't hold its sound format (${it.codecName})."
        }
        return try {
            SubtitleTracks.requireSupported(streams)
            null
        } catch (e: UnsupportedSubtitleException) {
            "MKV files can't hold its subtitle format."
        }
    }

    private fun isEightBit(format: String?): Boolean = format != null && format in EIGHT_BIT

    private fun isOdd(video: StreamInfo) = (video.width ?: 1) % 2 != 0 || (video.height ?: 1) % 2 != 0

    private val UNKNOWN = setOf("", "none", "unknown")

    /** FFmpeg knows their names, and has no decoder for them in this app. Neither does Android. */
    private val UNREADABLE = setOf("avs2", "avs3", "daala", "dnxuc", "evc", "jpegxs", "lcevc")
    private val HDR = setOf("smpte2084", "arib-std-b67")
    private val INTERLACED = setOf("tt", "bb", "tb", "bt")
    private val SOUND_MKV_CANNOT_HOLD = setOf("pcm_bluray", "pcm_dvd")
    private val EIGHT_BIT = setOf(
        "yuv420p", "yuvj420p", "yuv422p", "yuvj422p", "yuv444p", "yuvj444p", "yuv411p", "yuvj411p", "yuv410p",
        "yuv440p", "yuvj440p", "nv12", "nv21", "yuyv422", "uyvy422", "yuva420p"
    )
}

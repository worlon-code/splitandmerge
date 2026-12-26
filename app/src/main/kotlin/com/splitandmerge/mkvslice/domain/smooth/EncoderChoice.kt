package com.splitandmerge.mkvslice.domain.smooth

import android.media.MediaCodecList
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo

/** How large the new picture may be, compared with the one it replaces. */
enum class SmoothSize(val factor: Double) {
    SAME(1.0), BETTER(1.5), SMALLER(0.7);

    companion object {
        /** What a job's row says, or the usual choice when it says nothing that this version knows. */
        fun of(name: String?): SmoothSize = entries.firstOrNull { it.name == name } ?: SAME
    }
}

/** One of the phone's encoders, and what it can take. */
class PhoneEncoder(
    val codec: SmoothCodec,
    val maxBitsPerSecond: Long,
    val fits: (width: Int, height: Int) -> Boolean
) {
    companion object {
        /**
         * The encoders that FFmpeg gets when it asks Android for one: the first of each kind. Empty on a
         * phone that has none.
         */
        fun all(): List<PhoneEncoder> {
            val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { it.isEncoder }
            return SmoothCodec.entries.mapNotNull { codec ->
                val info = codecs.firstOrNull { codec.mimeType in it.supportedTypes } ?: return@mapNotNull null
                val video = info.getCapabilitiesForType(codec.mimeType).videoCapabilities ?: return@mapNotNull null
                PhoneEncoder(codec, video.bitrateRange.upper.toLong()) { width, height -> video.isSizeSupported(width, height) }
            }
        }
    }
}

/** The picture is handled in whole blocks of 16 pixels, and the rest is cut off when it is shown. */
internal fun takes(width: Int, height: Int, fits: (width: Int, height: Int) -> Boolean): Boolean =
    fits(width, height) || fits((width + 15) / 16 * 16, (height + 15) / 16 * 16)

/** One way to encode a video's picture. */
data class SmoothWay(val codec: SmoothCodec, val bitsPerSecond: Long)

/** Decides how a video's picture is encoded. */
object EncoderChoice {

    /** The ways to encode the picture of [probe], the best one first. Empty when none of the [encoders] can. */
    fun ways(probe: ProbeResult, size: SmoothSize, encoders: List<PhoneEncoder>): List<SmoothWay> {
        val video = SmoothCommand.mainVideo(probe.streams)
        val isEfficient = video.codecName in EFFICIENT
        val order = if (isEfficient || size == SmoothSize.SMALLER) {
            listOf(SmoothCodec.HEVC, SmoothCodec.H264)
        } else {
            // Every player can show H.264
            listOf(SmoothCodec.H264, SmoothCodec.HEVC)
        }
        val before = pictureBitsPerSecond(probe)
        return order.mapNotNull { codec -> encoders.firstOrNull { it.codec == codec } }
            .filter { it.canTake(video) }
            .map { encoder ->
                // H.264 needs more room for the same picture
                val more = if (isEfficient && encoder.codec == SmoothCodec.H264) 1.5 else 1.0
                val wanted = (before * size.factor * more).toLong().coerceAtLeast(LEAST_BITS_PER_SECOND)
                SmoothWay(encoder.codec, minOf(wanted, encoder.maxBitsPerSecond))
            }
    }

    /** How large the new video gets, at the most. */
    fun resultBytes(probe: ProbeResult, ways: List<SmoothWay>): Long {
        val length = probe.format.durationSeconds
        val rest = (probe.format.sizeBytes - pictureBitsPerSecond(probe) * length / 8).coerceAtLeast(0.0)
        return (rest + (ways.maxOfOrNull { it.bitsPerSecond } ?: 0L) * length / 8).toLong()
    }

    /** Bits per second of the picture alone. Many files only tell their size as a whole. */
    internal fun pictureBitsPerSecond(probe: ProbeResult): Long {
        val length = probe.format.durationSeconds
        if (length <= 0) return LEAST_BITS_PER_SECOND
        val whole = (probe.format.sizeBytes * 8 / length).toLong()
        val video = SmoothCommand.mainVideo(probe.streams)
        // The number can be left over from a file that this one was made of
        video.bitRate?.takeIf { it <= whole }?.let { return it }
        val sound = probe.streams.filter { it.codecType == "audio" }.sumOf { it.bitRate ?: 0L }
        return ((whole * PICTURE_SHARE).toLong() - sound).coerceAtLeast(whole / 4)
    }

    private fun PhoneEncoder.canTake(video: StreamInfo): Boolean {
        val width = video.width ?: return false
        val height = video.height ?: return false
        val sideways = video.rotation % 180 != 0
        return if (sideways) takes(height, width, fits) else takes(width, height, fits)
    }

    private val EFFICIENT = setOf("hevc", "vp9", "av1", "vvc")
    private const val PICTURE_SHARE = 0.95
    private const val LEAST_BITS_PER_SECOND = 200_000L
}

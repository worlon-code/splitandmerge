package com.splitandmerge.mkvslice.domain.smooth

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import com.splitandmerge.mkvslice.engine.StreamInfo

/**
 * The phone's own decoder for a picture format that the app's FFmpeg can't decode by itself. That is only
 * AV1: FFmpeg knows it, but its own decoder does nothing without a graphics chip that helps.
 */
class PhoneDecoder(
    /** FFmpeg's name for the format of the video. */
    val codecName: String,
    /** Whether it is a program and not a part of the chip. */
    val isSoftware: Boolean,
    val fits: (width: Int, height: Int) -> Boolean
) {
    /** What FFmpeg has to be told before the source, so that it decodes the track at [streamIndex] with this. */
    fun arguments(streamIndex: Int): List<String> = buildList {
        add("-c:$streamIndex"); add("${codecName}_mediacodec")
        // FFmpeg passes over Android's software decoders, unless it asks through Android's native interface
        if (isSoftware) { add("-ndk_codec:$streamIndex"); add("1") }
    }

    companion object {
        private const val AV1 = "av1"
        private const val AV1_MIME_TYPE = "video/av01"

        fun isNeededFor(video: StreamInfo): Boolean = video.codecName == AV1

        /**
         * The decoder that FFmpeg gets on this phone for the picture of [video], or null when there is none.
         * Most phones with Android 10 or later have one for AV1, also where the chip has none. Not all do.
         */
        fun of(video: StreamInfo): PhoneDecoder? {
            if (!isNeededFor(video)) return null
            val decoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                .filter { !it.isEncoder && AV1_MIME_TYPE in it.supportedTypes }
            val info = decoders.firstOrNull { !it.isProgram() } ?: decoders.firstOrNull() ?: return null
            val sizes = info.getCapabilitiesForType(AV1_MIME_TYPE).videoCapabilities ?: return null
            return PhoneDecoder(AV1, info.isProgram()) { width, height -> sizes.isSizeSupported(width, height) }
        }

        private fun MediaCodecInfo.isProgram(): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) isSoftwareOnly
            else name.startsWith("OMX.google.") || name.startsWith("c2.android.")
    }
}

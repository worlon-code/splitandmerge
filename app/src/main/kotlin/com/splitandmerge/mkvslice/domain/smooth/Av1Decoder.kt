package com.splitandmerge.mkvslice.domain.smooth

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import com.splitandmerge.mkvslice.engine.StreamInfo

/** A decoder that FFmpeg is told to use for the picture it reads. */
data class SourceDecoder(
    /** FFmpeg's name for it. */
    val name: String,
    /** FFmpeg passes over Android's software decoders, unless it asks through Android's native interface. */
    val isAndroidSoftware: Boolean = false
)

/**
 * What decodes an AV1 picture. FFmpeg's own AV1 decoder does nothing without a graphics chip that helps. The
 * phone's chip comes first, then Android's software decoder, then the dav1d that is part of the app's FFmpeg.
 * That dav1d is much the slowest: on a tablet it took more than twice as long as Android's.
 */
object Av1Decoder {

    private const val MIME_TYPE = "video/av01"
    val CHIP = SourceDecoder("av1_mediacodec")
    val ANDROID = SourceDecoder("av1_mediacodec", isAndroidSoftware = true)
    val DAV1D = SourceDecoder("libdav1d")

    /** The decoder of [video], or null when FFmpeg can choose by itself. */
    fun of(video: StreamInfo): SourceDecoder? {
        if (video.codecName != "av1") return null
        val width = video.width ?: 0
        val height = video.height ?: 0
        val phones = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { !it.isEncoder && MIME_TYPE in it.supportedTypes && it.takesSize(width, height) }
        return when {
            phones.any { !it.isProgram() } -> CHIP
            phones.isNotEmpty() -> ANDROID
            else -> DAV1D
        }
    }

    private fun MediaCodecInfo.takesSize(width: Int, height: Int): Boolean {
        val sizes = getCapabilitiesForType(MIME_TYPE).videoCapabilities ?: return false
        return takes(width, height) { w, h -> sizes.isSizeSupported(w, h) }
    }

    private fun MediaCodecInfo.isProgram(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) isSoftwareOnly
        else name.startsWith("OMX.google.") || name.startsWith("c2.android.")
}

package com.splitandmerge.mkvslice.domain.smooth

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import com.splitandmerge.mkvslice.engine.StreamInfo

/**
 * What decodes an AV1 picture. FFmpeg's own AV1 decoder does nothing without a graphics chip that helps, so it
 * is the phone's chip where that can, and else the dav1d that is part of the app's FFmpeg.
 */
object Av1Decoder {

    const val CHIP = "av1_mediacodec"
    const val DAV1D = "libdav1d"
    private const val MIME_TYPE = "video/av01"

    /** FFmpeg's name for the decoder of [video], or null when FFmpeg can choose by itself. */
    fun of(video: StreamInfo): String? = when {
        video.codecName != "av1" -> null
        chipTakes(video.width ?: 0, video.height ?: 0) -> CHIP
        else -> DAV1D
    }

    private fun chipTakes(width: Int, height: Int): Boolean =
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { !it.isEncoder && MIME_TYPE in it.supportedTypes && !it.isProgram() }
            .any { info ->
                val sizes = info.getCapabilitiesForType(MIME_TYPE).videoCapabilities
                sizes != null && takes(width, height) { w, h -> sizes.isSizeSupported(w, h) }
            }

    private fun MediaCodecInfo.isProgram(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) isSoftwareOnly
        else name.startsWith("OMX.google.") || name.startsWith("c2.android.")
}

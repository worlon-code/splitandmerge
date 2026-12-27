package com.splitandmerge.mkvslice.domain.smooth

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import com.splitandmerge.mkvslice.engine.StreamInfo

/**
 * What decodes an AV1 picture. FFmpeg's own AV1 decoder does nothing without a graphics chip that helps, so it
 * is the dav1d that is part of the app's FFmpeg, or the phone's chip. Which of the two is faster differs from
 * phone to phone, so [DecoderTrial] tries both where there is a chip.
 */
object Av1Decoder {

    const val CHIP = "av1_mediacodec"
    const val DAV1D = "libdav1d"
    private const val MIME_TYPE = "video/av01"

    /** The chip is only worth it when it takes this much of dav1d's time, or less. */
    private const val CHIP_WINS_AT = 0.9

    /** The faster one of the two, by the time each took for the same piece of video. Null is one that failed. */
    fun faster(dav1dNanos: Long?, chipNanos: Long?): String = when {
        chipNanos == null -> DAV1D
        dav1dNanos == null -> CHIP
        chipNanos <= dav1dNanos * CHIP_WINS_AT -> CHIP
        else -> DAV1D
    }

    /** The name of the phone's chip decoder for AV1 at this size, or null when it has none. */
    fun chipName(width: Int, height: Int): String? = ChipDecoder.name(MIME_TYPE, width, height)
}

/** The decoders that are part of the phone's chip. Android's own programs are not. */
object ChipDecoder {

    /** The name of the first one for this kind of video and size, or null when there is none. */
    fun name(mimeType: String, width: Int, height: Int): String? =
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { !it.isEncoder && mimeType in it.supportedTypes && !it.isProgram() }
            .firstOrNull { info ->
                val sizes = info.getCapabilitiesForType(mimeType).videoCapabilities
                sizes != null && takes(width, height) { w, h -> sizes.isSizeSupported(w, h) }
            }?.name

    private fun MediaCodecInfo.isProgram(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) isSoftwareOnly
        else name.startsWith("OMX.google.") || name.startsWith("c2.android.")
}

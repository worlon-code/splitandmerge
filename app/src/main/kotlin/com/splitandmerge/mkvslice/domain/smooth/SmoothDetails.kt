package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.engine.StreamInfo
import java.util.Locale
import kotlin.math.roundToInt

/** How a smooth seeking job was done, in rows that the user can read. It is kept with the job as text. */
object SmoothDetails {

    fun of(video: StreamInfo, choice: DecoderChoice, way: SmoothWay, secondsTaken: Double? = null): String = buildList {
        add("Video" to listOfNotNull(
            nameOf(video.codecName), "${video.width}x${video.height}", video.frameRate?.let { "${rate(it)} fps" }
        ).joinToString(" · "))
        add("Read with" to when (choice.decoder) {
            Av1Decoder.DAV1D -> "dav1d (software)"
            Av1Decoder.CHIP -> "The phone's AV1 chip"
            DecoderChoice.CHIP_ALONE -> "The phone's video chip, straight to its encoder"
            else -> "FFmpeg's own choice"
        })
        why(choice)?.let { add("Why" to it) }
        val megabits = String.format(Locale.US, "%.1f", way.bitsPerSecond / 1e6)
        add("Written with" to "${nameOf(way.codec.name.lowercase(Locale.ROOT))}, the phone's encoder · $megabits Mbit/s")
        secondsTaken?.let { add("Time taken" to duration(it)) }
    }.joinToString("\n") { "${it.first}\t${it.second}" }

    /** The rows of a text made by [of], or none. */
    fun rows(text: String?): List<Pair<String, String>> =
        text.orEmpty().lines().filter { '\t' in it }.map { it.substringBefore('\t') to it.substringAfter('\t') }

    fun duration(seconds: Double): String {
        val all = seconds.roundToInt()
        return when {
            all >= 3600 -> "${all / 3600} h ${all % 3600 / 60} min"
            all >= 60 -> "${all / 60} min ${all % 60} s"
            else -> "$all s"
        }
    }

    private fun why(choice: DecoderChoice): String? = when (choice.reason) {
        DecoderChoice.Reason.TRIAL -> "Trial: dav1d ${took(choice.dav1dMillis)}, chip ${took(choice.chipMillis)}"
        DecoderChoice.Reason.REMEMBERED -> "Remembered from an earlier trial"
        DecoderChoice.Reason.SHORT_VIDEO -> "Short video, so no trial"
        DecoderChoice.Reason.NO_CHIP -> "This phone has no AV1 chip for this size"
        DecoderChoice.Reason.CHIP_FAILED -> "The chip failed during the job"
        null -> null
    }

    private fun took(millis: Long?): String = millis?.let { String.format(Locale.US, "%.1f s", it / 1000.0) } ?: "failed"

    private fun nameOf(codec: String): String = when (codec) {
        "h264" -> "H.264"
        "mpeg4" -> "MPEG-4"
        "mpeg2video" -> "MPEG-2"
        else -> codec.uppercase(Locale.ROOT)
    }

    private fun rate(fps: Double): String = String.format(Locale.US, "%.2f", fps).trimEnd('0').trimEnd('.')
}

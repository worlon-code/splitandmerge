package com.splitandmerge.mkvslice.smooth

import android.content.Context
import android.media.MediaCodecInfo.EncoderCapabilities
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import com.splitandmerge.mkvslice.domain.smooth.ChipEncoder
import com.splitandmerge.mkvslice.domain.smooth.EncoderChoice
import com.splitandmerge.mkvslice.domain.smooth.PhoneEncoder
import com.splitandmerge.mkvslice.domain.smooth.SmoothCodec
import com.splitandmerge.mkvslice.domain.smooth.SmoothCommand
import com.splitandmerge.mkvslice.domain.smooth.SmoothSize
import com.splitandmerge.mkvslice.domain.smooth.SmoothWay
import com.splitandmerge.mkvslice.engine.EngineEvent
import com.splitandmerge.mkvslice.engine.FfmpegEngine
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import java.io.File
import java.util.Locale

/** Finds out why the chip writes more than it is asked for. For the test branch only. */
class ChipSizeTrial(
    private val context: Context, private val probeEngine: FfprobeEngine, private val ffmpeg: FfmpegEngine,
    private val chip: ChipEncoder, private val say: (String) -> Unit
) {
    private class Try(val name: String, val codec: SmoothCodec = SmoothCodec.HEVC, val size: Double = 1.0, val change: MediaFormat.() -> Unit = {})

    private val tries = listOf(
        Try("as in the app"),
        Try("as in the app, half the rate", size = 0.5),
        Try("as in the app, twice the rate", size = 2.0),
        Try("variable") { setInteger(MediaFormat.KEY_BITRATE_MODE, EncoderCapabilities.BITRATE_MODE_VBR) },
        Try("steady, QP up to 51") { maxQp() },
        Try("variable, QP up to 51") { setInteger(MediaFormat.KEY_BITRATE_MODE, EncoderCapabilities.BITRATE_MODE_VBR); maxQp() },
        Try("variable, no quality floor") {
            setInteger(MediaFormat.KEY_BITRATE_MODE, EncoderCapabilities.BITRATE_MODE_VBR)
            setInteger("android._encoding-quality-level", 0)
        },
        Try("steady, no hurry") { removeKey(MediaFormat.KEY_OPERATING_RATE); removeKey(MediaFormat.KEY_PRIORITY) },
        Try("steady, hurry 120") { setInteger(MediaFormat.KEY_OPERATING_RATE, 120) },
        Try("steady, a keyframe every 5 s") { setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 5) },
        Try("H.264 as in the app, 1.5 times the rate", SmoothCodec.H264, 1.5)
    )

    private fun MediaFormat.maxQp() {
        if (Build.VERSION.SDK_INT >= 31) setInteger(MediaFormat.KEY_VIDEO_QP_MAX, 51)
    }

    suspend fun run(video: File, isWhole: Boolean) {
        say("PHONE ${Build.MODEL} Android ${Build.VERSION.RELEASE}, heat ${heat()}")
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { it.isEncoder }.forEach { info ->
            SmoothCodec.entries.filter { it.mimeType in info.supportedTypes }.forEach { codec ->
                val can = info.getCapabilitiesForType(codec.mimeType)
                val modes = listOf("CQ" to 0, "VBR" to 1, "CBR" to 2, "CBR-FD" to 3).filter { can.encoderCapabilities.isBitrateModeSupported(it.second) }
                say("ENCODER ${info.name} ${codec.mimeType} rates ${can.videoCapabilities.bitrateRange} modes ${modes.map { it.first }}")
            }
        }
        val probe = probeEngine.probeForEncoding(video.path)
        val rate = EncoderChoice.pictureBitsPerSecond(probe)
        say("VIDEO %.0f s, %d bytes, picture %d bits per second".format(Locale.ROOT, probe.format.durationSeconds, probe.format.sizeBytes, rate))
        val output = File(context.cacheDir, "chip_size.ts")
        try {
            for (start in STARTS) {
                chip.part = start * 1_000_000L..(start + LENGTH) * 1_000_000L
                for (one in tries) {
                    chip.change = one.change
                    val way = SmoothWay(one.codec, (rate * one.size).toLong())
                    val began = SystemClock.elapsedRealtime()
                    val end = runCatching { chip.encode(video.path, probe, way, output) { _, _ -> } }
                    val taken = (SystemClock.elapsedRealtime() - began) / 1000.0
                    say(
                        "RESULT | from %d s | %s | asked %.2f Mbit/s, got %.2f, the original has %.2f there | %.1f s | %.1f times | heat %s | %s".format(
                            Locale.ROOT, start, one.name, way.bitsPerSecond / 1e6, output.length() * 8 / 1e6 / LENGTH,
                            chip.bytesRead * 8 / 1e6 / LENGTH, taken, LENGTH / taken, heat(), end.exceptionOrNull()?.toString() ?: "ok"
                        )
                    )
                    say("  TAKEN AS ${chip.takenAs}")
                }
                chip.change = {}
                val began = SystemClock.elapsedRealtime()
                var code = -1
                ffmpeg.execute(
                    SmoothCommand.encodePicture(
                        video.path, output.path, probe.streams, SmoothCodec.HEVC, rate, part = SmoothCommand.Part(start.toDouble(), LENGTH)
                    )
                ).collect { if (it is EngineEvent.Completed) code = it.exitCode }
                val taken = (SystemClock.elapsedRealtime() - began) / 1000.0
                say(
                    "RESULT | from %d s | FFmpeg, as in 0.0.19 | asked %.2f Mbit/s, got %.2f | %.1f s | exit code %d".format(
                        Locale.ROOT, start, rate / 1e6, output.length() * 8 / 1e6 / LENGTH, taken, code
                    )
                )
            }
            if (isWhole) {
                chip.part = null
                chip.change = {}
                val way = EncoderChoice.ways(probe, SmoothSize.SAME, PhoneEncoder.all()).first()
                val began = SystemClock.elapsedRealtime()
                var last = 0L
                chip.encode(video.path, probe, way, output) { seconds, speed ->
                    val now = SystemClock.elapsedRealtime()
                    if (now - last > 20_000) {
                        last = now
                        say("  WHOLE %.0f s done, %.1f times, %.2f Mbit/s, heat %s".format(Locale.ROOT, seconds, speed, output.length() * 8 / 1e6 / seconds.coerceAtLeast(1.0), heat()))
                    }
                }
                say("RESULT | whole | %.1f s | %d bytes | heat %s".format(Locale.ROOT, (SystemClock.elapsedRealtime() - began) / 1000.0, output.length(), heat()))
            }
        } finally {
            chip.part = null
            chip.change = {}
            output.delete()
        }
    }

    private fun heat() = if (Build.VERSION.SDK_INT >= 29) context.getSystemService(PowerManager::class.java).currentThermalStatus else -1

    private companion object {
        val STARTS = listOf(60, 300)
        const val LENGTH = 60
    }
}

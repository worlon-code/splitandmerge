package com.splitandmerge.mkvslice.smooth

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.MediaStore
import android.view.Surface
import androidx.annotation.RequiresApi
import com.antonkarpenko.ffmpegkit.FFmpegKit
import com.antonkarpenko.ffmpegkit.FFmpegSession
import com.antonkarpenko.ffmpegkit.FFprobeKit
import com.antonkarpenko.ffmpegkit.ReturnCode
import com.splitandmerge.mkvslice.domain.smooth.PhoneDecoder
import com.splitandmerge.mkvslice.domain.smooth.SeekCheck
import com.splitandmerge.mkvslice.domain.smooth.SmoothCodec
import com.splitandmerge.mkvslice.domain.smooth.SmoothCommand
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.impl.FfmpegInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import kotlin.math.ceil

/**
 * Measures whether the phone's own encoder is good enough for the smooth seeking plan: how fast it
 * is, how large and how good its files are, and how quickly a player then jumps. Debug builds only.
 */
class SmoothTrial(
    private val context: Context,
    private val probe: FfprobeEngine,
    private val say: (String) -> Unit
) {
    /** One way to encode. [size] is the picture's size in bits, compared with the source. */
    data class Way(
        val codec: SmoothCodec,
        val size: Double = 1.0,
        val phoneDecoder: Boolean = false,
        val profile: String? = null
    ) {
        val label = codec.name + (profile?.let { " $it" } ?: "") + " x$size" +
            if (phoneDecoder) ", phone decoder" else ""
    }

    data class Outcome(
        val way: Way,
        val error: String?,
        val speed: Double = 0.0,
        val longestGap: Double = 0.0,
        val packets: List<Int> = emptyList(),
        val likeness: Double? = null
    )

    private val dir = File(context.getExternalFilesDir(null), "smooth").apply { mkdirs() }

    /** Whether the phone has an encoder for [codec]. */
    fun has(codec: SmoothCodec): Boolean = encoders(codec).isNotEmpty()

    private fun encoders(codec: SmoothCodec) = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        .filter { it.isEncoder && codec.mimeType in it.supportedTypes }

    fun describePhone() {
        say("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
        SmoothCodec.entries.forEach { codec ->
            val found = encoders(codec)
            if (found.isEmpty()) say("  ${codec.name}: no encoder")
            found.forEach { say("  ${codec.name}: " + describe(it, codec.mimeType)) }
        }
    }

    private fun describe(info: MediaCodecInfo, mimeType: String): String {
        val video = info.getCapabilitiesForType(mimeType).videoCapabilities
        val hardware = if (Build.VERSION.SDK_INT >= 29) { if (info.isHardwareAccelerated) "hardware" else "software" } else "?"
        return "${info.name}, $hardware, up to ${video.supportedWidths.upper}x${video.supportedHeights.upper}, " +
            "${video.bitrateRange.upper / 1_000_000} Mbit/s"
    }

    /**
     * Makes a video that is hard to jump in: a keyframe only every 20 seconds or so, moving
     * pictures with grain, two audio tracks and subtitles. [encoder] makes the picture. The one that
     * is built into FFmpeg works on every phone. A keyframe comes every [gap] seconds.
     */
    suspend fun makeSample(
        width: Int, height: Int, rate: Int, seconds: Int, megabits: Int, encoder: String = "mpeg4", gap: Int = 20
    ): File {
        val words = File(dir, "words.srt").apply {
            writeText("1\n00:00:01,000 --> 00:00:02,000\nHello\n\n2\n00:00:04,000 --> 00:00:05,000\nGoodbye\n")
        }
        val file = File(dir, "sample_$height.mkv")
        // Not straight into the MKV file, because of what [SmoothCommand.encodePicture] says
        val picture = File(dir, "sample.ts")
        val start = System.nanoTime()
        ffmpeg(
            "-y",
            "-f", "lavfi", "-i", "testsrc2=size=${width}x$height:rate=$rate:duration=$seconds,noise=alls=10:allf=t",
            "-c:v", encoder, "-b:v", "${megabits}M", "-g", "${rate * gap}", "-bf", "0",
            "-pix_fmt", if (encoder == "mpeg4") "yuv420p" else "nv12",
            "-muxdelay", "0", "-muxpreload", "0", "-f", "mpegts", picture.path
        ).let { check(ReturnCode.isSuccess(it.returnCode)) { "Making the sample's picture failed: ${reason(it)}" } }
        ffmpeg(
            "-y", "-i", picture.path,
            "-f", "lavfi", "-i", "sine=frequency=440:beep_factor=4:duration=$seconds",
            "-f", "lavfi", "-i", "sine=frequency=880:duration=$seconds",
            "-i", words.path,
            "-map", "0:v", "-map", "1:a", "-map", "2:a", "-map", "3:s",
            "-c:v", "copy", "-c:a", "aac", "-c:s", "subrip",
            "-metadata:s:a:0", "language=tel", "-metadata:s:a:1", "language=eng",
            file.path
        ).let { check(ReturnCode.isSuccess(it.returnCode)) { "Making the sample failed: ${reason(it)}" } }
        picture.delete()
        say("Sample ${width}x$height, $rate fps, $seconds s made in ${seconds(start)} s")
        return file
    }

    /**
     * Puts a video to split and merge in the folder Download/[TEST_FOLDER], for a phone that has none. The
     * picture shows its time and the sound beeps every second, so a bad join can be seen and heard.
     */
    @RequiresApi(29)
    suspend fun makeTestVideo(seconds: Int, height: Int, megabits: Int, encoder: String = "mpeg4"): Uri {
        val sample = makeSample(height * 16 / 9, height, 30, seconds, megabits, encoder, gap = 2)
        val resolver = context.contentResolver
        val entry = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "Test video.mkv")
            put(MediaStore.Downloads.MIME_TYPE, "video/x-matroska")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/$TEST_FOLDER")
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, entry)) { "Download can't be written to" }
        try {
            withContext(Dispatchers.IO) {
                checkNotNull(resolver.openOutputStream(uri)) { "The video can't be written" }.use { out ->
                    sample.inputStream().use { it.copyTo(out, 1 shl 20) }
                }
            }
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        say("Test video: ${megabytes(sample.length())} MB, in Download/$TEST_FOLDER")
        sample.delete()
        return uri
    }

    /** Encodes [source] in every one of [ways]. With a [surface], a player then tries to jump in each result. */
    suspend fun run(source: String, ways: List<Way>, surface: Surface? = null): List<Outcome> {
        val before = probe.probeForEncoding(source)
        val video = before.streams.first { it.codecType == "video" && !it.isCover }
        val length = before.format.durationSeconds
        val bits = (before.format.sizeBytes * 8 / length * PICTURE_SHARE).toLong()
        val gap = SeekCheck.longestGap(probe.keyframes(source).map { it.time }, length)
        val packets = packets(source)
        say(
            "Source: ${video.codecName} ${video.pixelFormat} ${video.width}x${video.height}, ${number(video.frameRate ?: 0.0)} fps (measured ${number(video.measuredFrameRate ?: 0.0)}), " +
                "${number(length)} s, ${megabytes(before.format.sizeBytes)} MB, longest gap ${number(gap)} s"
        )
        say("  packets $packets" + jumps(source, length, surface))
        return ways.map { way ->
            if (!has(way.codec)) {
                say("${way.label}: skipped, no encoder")
                return@map Outcome(way, error = "no encoder")
            }
            encode(source, before, bits, packets, way, surface)
        }
    }

    private suspend fun encode(
        source: String, before: ProbeResult, bits: Long, packets: List<Int>, way: Way, surface: Surface?
    ): Outcome {
        val length = before.format.durationSeconds
        val output = File(dir, "result.mkv").apply { delete() }
        val video = before.streams.first { it.codecType == "video" && !it.isCover }
        val decoder = PhoneDecoder(video.codecName, isSoftware = false) { _, _ -> true }.takeIf { way.phoneDecoder }
        val videoBits = (bits * way.size).toLong()
        val picture = File(dir, "picture.ts").apply { delete() }
        // An encoder that is this slow is of no use, or it has stopped answering
        val limit = 60 + length * 4
        val start = System.nanoTime()
        val encoded = ffmpeg(
            *SmoothCommand.encodePicture(
                readable(source), picture.path, before.streams, way.codec, videoBits, decoder, way.profile
            ).toTypedArray(), limitSeconds = limit
        )
        val session = if (!ReturnCode.isSuccess(encoded.returnCode)) encoded else {
            ffmpeg(*SmoothCommand.join(picture.path, readable(source), output.path, before.streams).toTypedArray())
        }
        picture.delete()
        val taken = seconds(start)
        if (!ReturnCode.isSuccess(session.returnCode)) {
            val why = reason(session)
            say("${way.label}: FAILED. $why")
            return Outcome(way, error = why)
        }
        val after = probe.probe(output.path)
        val gap = SeekCheck.longestGap(probe.keyframes(output.path).map { it.time }, after.format.durationSeconds)
        val kept = packets(output.path)
        val likeness = likeness(source, output.path)
        val result = after.streams.first { it.codecType == "video" && !it.isCover }
        say(
            "${way.label}: ${number(length / taken)}x real time ($taken s), ${megabytes(after.format.sizeBytes)} MB, " +
                "${result.codecName} ${result.profile}, longest gap ${number(gap)} s"
        )
        say(
            "  likeness ${likeness ?: "?"}, length ${number(after.format.durationSeconds)} s, packets " +
                (if (kept == packets) "all kept" else "$kept") + jumps(output.path, length, surface) + heat()
        )
        return Outcome(way, null, length / taken, gap, kept, likeness)
    }

    /** How long a player takes to show the picture at exact places all over the video. */
    private suspend fun jumps(path: String, length: Double, surface: Surface?): String {
        if (surface == null) return ""
        val times = withTimeoutOrNull(90_000) {
            withContext(Dispatchers.Main) {
                val player = MediaPlayer()
                try {
                    if (path.startsWith("content:")) player.setDataSource(context, Uri.parse(path)) else player.setDataSource(path)
                    player.setSurface(surface)
                    val ready = CompletableDeferred<Unit>()
                    player.setOnPreparedListener { ready.complete(Unit) }
                    player.setOnErrorListener { _, what, extra ->
                        ready.completeExceptionally(IllegalStateException("player error $what/$extra")); true
                    }
                    player.prepareAsync()
                    ready.await()
                    PLACES.map { place ->
                        val done = CompletableDeferred<Unit>()
                        player.setOnSeekCompleteListener { done.complete(Unit) }
                        val start = System.nanoTime()
                        player.seekTo((length * place * 1000).toLong(), MediaPlayer.SEEK_CLOSEST)
                        done.await()
                        (System.nanoTime() - start) / 1_000_000
                    }
                } catch (e: Exception) {
                    say("  the player can't open it: ${e.message}")
                    null
                } finally {
                    player.release()
                }
            }
        }
        return times?.sorted()?.let { ", jump ${it[it.size / 2]} ms (slowest ${it.last()} ms)" } ?: ", jumps not measured"
    }

    /** 1.0 means the same picture. Compares the first 20 seconds, picture by picture. */
    private suspend fun likeness(source: String, result: String): Double? {
        val session = ffmpeg(
            "-t", "20", "-i", result, "-t", "20", "-i", readable(source),
            "-lavfi", "[0:v:0]format=yuv420p[a];[1:v:0]format=yuv420p[b];[a][b]ssim", "-an", "-sn", "-f", "null", "-"
        )
        return Regex("All:([0-9.]+)").findAll(session.allLogsAsString.orEmpty()).lastOrNull()?.groupValues?.get(1)?.toDoubleOrNull()
    }

    /** Packets of every video, audio and subtitle track. */
    private suspend fun packets(path: String): List<Int> = withContext(Dispatchers.IO) {
        FFprobeKit.executeWithArguments(
            arrayOf(
                "-v", "error", "-count_packets", "-show_entries", "stream=codec_type,nb_read_packets", "-of", "csv=p=0",
                readable(path)
            )
        ).output.orEmpty().trim().lines().map { it.split(",") }
            .filter { it.size >= 2 && it[0] in listOf("video", "audio", "subtitle") }
            .mapNotNull { it[1].toIntOrNull() }
    }

    private fun heat(): String {
        if (Build.VERSION.SDK_INT < 29) return ""
        return ", heat level ${context.getSystemService(PowerManager::class.java).currentThermalStatus} of 6"
    }

    private fun readable(path: String): String = FfmpegInput.pathOf(context, path)

    /** A phone's encoder can stop answering. The session then has no return code. */
    internal suspend fun ffmpeg(vararg arguments: String, limitSeconds: Double = 600.0): FFmpegSession {
        val done = CompletableDeferred<Unit>()
        val session = FFmpegKit.executeWithArgumentsAsync(arguments) { done.complete(Unit) }
        // Real time, also in a test that has a clock of its own
        val inTime = withContext(Dispatchers.Default) {
            try {
                withTimeoutOrNull((limitSeconds * 1000).toLong()) { done.await() } != null
            } catch (e: CancellationException) {
                FFmpegKit.cancel(session.sessionId)
                throw e
            }
        }
        if (!inTime) {
            say("  stuck: no result after ${number(limitSeconds)} s")
            FFmpegKit.cancel(session.sessionId)
        }
        return session
    }

    private fun reason(session: FFmpegSession): String =
        session.allLogsAsString.orEmpty().lines().filter { it.isNotBlank() }.takeLast(12).joinToString(" / ").take(1500)

    private fun seconds(startNanos: Long): Double = ceil((System.nanoTime() - startNanos) / 1e8) / 10

    private fun number(value: Double) = String.format(Locale.US, "%.2f", value)

    private fun megabytes(bytes: Long) = number(bytes / 1e6)

    companion object {
        const val TEST_FOLDER = "Splitter test"

        /** What is left for the picture in a normal video, after its sound. */
        private const val PICTURE_SHARE = 0.95
        private val PLACES = listOf(0.97, 0.13, 0.62, 0.31, 0.88, 0.05, 0.49, 0.74, 0.22, 0.55)
    }
}

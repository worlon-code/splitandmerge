package com.splitandmerge.speedtest

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import com.antonkarpenko.ffmpegkit.FFmpegKit
import com.antonkarpenko.ffmpegkit.FFprobeKit
import java.io.File
import java.util.Locale
import java.util.TreeMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** [today] is what Video Splitter does now with such a video: its decoder, its encoder and its bit rate. */
class Clip(
    val name: String, val asset: String, val decoder: String?, val chipDecoder: String, val encoder: String,
    val mimeType: String, val bitsPerSecond: Int, val rate: Int
)

enum class Way(val label: String) {
    TODAY("today"),
    CHIP_FFMPEG("chip only, FFmpeg"),
    CHIP_ANDROID("chip only, Android"),
    CHIP_ANDROID_FASTER("chip only, Android, asked to hurry"),
    CHIP_ANDROID_TWICE("chip only, Android, two at once")
}

class SpeedTest(private val context: Context, private val seconds: Int, private val only: String?) {

    private val clips = listOf(
        Clip("1080p H.264", "h264_1080p.mkv", null, "h264_mediacodec", "h264_mediacodec", "video/avc", 8_000_000, 30),
        Clip("1080p AV1", "av1_1080p.mkv", "libdav1d", "av1_mediacodec", "hevc_mediacodec", "video/hevc", 3_000_000, 30),
        Clip("4K H.264", "h264_4k.mkv", null, "h264_mediacodec", "h264_mediacodec", "video/avc", 25_000_000, 24)
    ).filter { only == null || it.name.contains(only, ignoreCase = true) }

    private val dir = File(context.cacheDir, "speed").apply { deleteRecursively(); mkdirs() }
    private val power = context.getSystemService(PowerManager::class.java)
    private val expected = HashMap<Clip, Packets>()

    fun run() {
        Report.line("PHONE ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, ${Build.HARDWARE}, " +
            "${Runtime.getRuntime().availableProcessors()} cores")
        clips.forEach(::prepare)

        Report.line("PART 1: this app in front")
        pass("front", listOf(Way.TODAY, Way.CHIP_FFMPEG, Way.CHIP_ANDROID, Way.CHIP_ANDROID_FASTER, Way.CHIP_ANDROID_TWICE))

        Report.line("PART 2: Android's Settings in front")
        val open = MainActivity.openAnotherApp
        if (open == null) Report.line("NOTE this app was never in front")
        open?.invoke()
        repeat(60) { if (MainActivity.isInFront) Thread.sleep(1_000) }
        // Android moves an app to the slower group a moment after it leaves the screen
        Thread.sleep(10_000)
        if (MainActivity.isInFront) Report.line("NOTE this app is still in front, so part 2 is not behind another app")
        pass("behind", listOf(Way.TODAY, Way.CHIP_ANDROID))
        dir.deleteRecursively()
    }

    private fun pass(place: String, ways: List<Way>) {
        for (clip in clips) for (way in ways) {
            // Enough to try these on one kind of video
            if (way !in listOf(Way.TODAY, Way.CHIP_ANDROID) && clip != clips.first()) continue
            one(place, clip, way)
            Thread.sleep(4_000)
        }
    }

    private fun prepare(clip: Clip) {
        val short = File(dir, "short_${clip.asset}")
        context.assets.open(clip.asset).use { from -> short.outputStream().use { from.copyTo(it) } }
        val limit = if (seconds > 0) arrayOf("-t", seconds.toString()) else emptyArray()
        val code = FFmpegKit.executeWithArguments(
            arrayOf("-nocopyts", "-hide_banner", "-y", "-stream_loop", "2", "-i", short.path, *limit, "-c", "copy", source(clip).path)
        ).returnCode?.value
        short.delete()
        expected[clip] = packets(source(clip))
        val made = expected.getValue(clip)
        Report.line("CLIP ${clip.name}: ${made.count} pictures, %.1f s, %.1f MB, exit code $code"
            .format(Locale.ROOT, made.count / clip.rate.toDouble(), source(clip).length() / 1e6))
    }

    private fun source(clip: Clip) = File(dir, clip.asset)

    private fun one(place: String, clip: Clip, way: Way) {
        val made = expected.getValue(clip)
        val isFfmpeg = way == Way.TODAY || way == Way.CHIP_FFMPEG
        val output = File(dir, if (isFfmpeg) "out.ts" else "out.mp4").apply { delete() }
        val second = File(dir, "out2.mp4").apply { delete() }
        val heat = heat()
        val watcher = Watcher(power).apply { start() }
        val cpu = Process.getElapsedCpuTime()
        val began = SystemClock.elapsedRealtime()
        val outcome = runCatching {
            when (way) {
                Way.TODAY, Way.CHIP_FFMPEG -> ffmpeg(if (way == Way.TODAY) today(clip, output) else chip(clip, output), output)
                Way.CHIP_ANDROID -> android(clip, output, null)
                Way.CHIP_ANDROID_FASTER -> android(clip, output, clip.rate * 8)
                Way.CHIP_ANDROID_TWICE -> {
                    val pool = Executors.newFixedThreadPool(2)
                    try {
                        val both = listOf(output, second).map { pool.submit<String> { android(clip, it, null) } }
                        both.map { it.get() }.first()
                    } finally { pool.shutdown() }
                }
            }
        }
        val taken = (SystemClock.elapsedRealtime() - began) / 1000.0
        val cpuSeconds = (Process.getElapsedCpuTime() - cpu) / 1000.0
        watcher.finish()
        val length = made.count / clip.rate.toDouble() * if (way == Way.CHIP_ANDROID_TWICE) 2 else 1
        val head = "RESULT | $place | ${clip.name} | ${way.label}"
        val around = "cpu ${one(cpuSeconds)} s | ${watcher.summary()} | heat $heat to ${heat()}"
        outcome.onFailure {
            Report.line("$head | FAILED after ${one(taken)} s: ${it.cause ?: it} | $around")
        }.onSuccess { how ->
            val got = packets(output)
            // In front only, because it takes a while on slow cores
            val same = if (place == "front") similarity(output, source(clip)) else "not checked"
            Report.line("$head | ${one(taken)} s | ${two(length / taken)} times playing speed | $around | " +
                "pictures ${got.count} of ${made.count} | longest keyframe gap ${two(got.longestGap)} s | " +
                "${one(output.length() / 1e6)} MB of ${one(source(clip).length() / 1e6)} | similarity $same | $how")
        }
        output.delete()
        second.delete()
    }

    private fun android(clip: Clip, output: File, operatingRate: Int?): String =
        ChipOnly.run(source(clip), output, clip.mimeType, clip.bitsPerSecond, Long.MAX_VALUE, operatingRate)

    /** The same command as SmoothCommand.encodePicture in Video Splitter. */
    private fun today(clip: Clip, output: File): List<String> = buildList {
        addAll(listOf("-nocopyts", "-hide_banner", "-y"))
        clip.decoder?.let { add("-c:0"); add(it) }
        addAll(listOf("-copyts", "-i", source(clip).path, "-map", "0:0"))
        addAll(encoder(clip))
        addAll(listOf("-pix_fmt", "nv12"))
        addAll(ending(output))
    }

    /**
     * The pictures stay on the chip: the decoder writes them to a window that the encoder reads. This FFmpeg package
     * stops at the first picture ("requires hw_frames_ctx to be non-NULL"), so one try per test is enough.
     */
    private fun chip(clip: Clip, output: File): List<String> = buildList {
        addAll(listOf("-nocopyts", "-hide_banner", "-y"))
        addAll(listOf("-init_hw_device", "mediacodec=mc,create_window=1"))
        addAll(listOf("-hwaccel", "mediacodec", "-hwaccel_device", "mc", "-hwaccel_output_format", "mediacodec"))
        addAll(listOf("-ndk_codec", "1", "-c:0", clip.chipDecoder))
        addAll(listOf("-copyts", "-i", source(clip).path, "-map", "0:0"))
        addAll(encoder(clip))
        addAll(listOf("-ndk_codec", "1"))
        addAll(ending(output))
    }

    private fun encoder(clip: Clip) = listOf(
        "-c:v", clip.encoder, "-b:v", clip.bitsPerSecond.toString(), "-g", clip.rate.toString(), "-bf", "0"
    )

    private fun ending(output: File) = listOf(
        "-fps_mode", "passthrough", "-enc_time_base", "-1", "-muxdelay", "0", "-muxpreload", "0", "-f", "mpegts", output.path
    )

    private fun ffmpeg(arguments: List<String>, output: File): String {
        val end = CountDownLatch(1)
        val exit = AtomicInteger(-1)
        val session = FFmpegKit.executeWithArgumentsAsync(arguments.toTypedArray()) { done ->
            exit.set(done.returnCode?.value ?: -1)
            end.countDown()
        }
        var size = -1L
        var still = 0
        while (!end.await(100, TimeUnit.MILLISECONDS)) {
            val now = output.length()
            if (now != size) { size = now; still = 0 } else still++
            if (still > 600) {
                FFmpegKit.cancel(session.sessionId)
                end.await(10, TimeUnit.SECONDS)
                error("nothing came out for 60 seconds. ${complaints(session.allLogsAsString)}")
            }
        }
        check(exit.get() == 0) { "exit code ${exit.get()}. ${complaints(session.allLogsAsString)}" }
        return "FFmpeg"
    }

    private fun complaints(log: String?): String {
        val lines = log.orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("frame=") }
        lines.forEach { android.util.Log.i("SPEEDTEST_FFMPEG", it) }
        return lines.filter { Regex("error|fail|missing|invalid|not |unable|impossible", RegexOption.IGNORE_CASE).containsMatchIn(it) }
            .take(6).joinToString(" / ").take(700)
    }

    class Packets(val count: Int, val longestGap: Double)

    private fun packets(file: File): Packets {
        val text = FFprobeKit.executeWithArguments(
            arrayOf("-v", "error", "-select_streams", "v:0", "-show_entries", "packet=pts_time,flags", "-of", "csv=p=0", file.path)
        ).output.orEmpty()
        val rows = text.lines().map { it.split(",") }.filter { it.size >= 2 && it[0].toDoubleOrNull() != null }
        val times = rows.map { it[0].toDouble() }
        val keys = rows.filter { it[1].startsWith("K") }.map { it[0].toDouble() }.sorted()
        val ends = keys + listOfNotNull(times.maxOrNull())
        return Packets(rows.size, ends.zipWithNext { a, b -> b - a }.maxOrNull() ?: 0.0)
    }

    /** 1 is the same picture. Compares the first two seconds, which also shows pictures in the wrong order. */
    private fun similarity(made: File, source: File): String {
        val log = FFmpegKit.executeWithArguments(arrayOf(
            "-nocopyts", "-hide_banner", "-t", "2", "-i", made.path, "-t", "2", "-i", source.path, "-lavfi",
            "[0:v:0]setpts=PTS-STARTPTS,format=yuv420p[a];[1:v:0]setpts=PTS-STARTPTS,format=yuv420p[b];[a][b]ssim", "-f", "null", "-"
        )).allLogsAsString.orEmpty()
        return Regex("All:([0-9.]+)").find(log)?.groupValues?.get(1) ?: "unknown"
    }

    private fun one(number: Double) = "%.1f".format(Locale.ROOT, number)
    private fun two(number: Double) = "%.2f".format(Locale.ROOT, number)

    private fun heat() = power.currentThermalStatus

    /** Which cores Android lets this app use while a run goes on, and whether it really was where it should be. */
    class Watcher(private val power: PowerManager) : Thread("watcher") {
        @Volatile private var isOver = false
        private val cores = TreeMap<String, Int>()
        private val groups = TreeMap<String, Int>()
        private var looks = 0
        private var inFront = 0
        private var screenOn = 0

        override fun run() {
            while (!isOver) {
                looks++
                if (MainActivity.isInFront) inFront++
                if (power.isInteractive) screenOn++
                File("/proc/self/task").list().orEmpty().forEach { task ->
                    runCatching {
                        File("/proc/self/task/$task/status").readLines().firstOrNull { it.startsWith("Cpus_allowed_list") }
                            ?.substringAfter(":")?.trim()?.let { cores.merge(it, 1, Int::plus) }
                    }
                }
                runCatching { groups.merge(File("/proc/self/cpuset").readText().trim(), 1, Int::plus) }
                try { sleep(1_000) } catch (e: InterruptedException) { break }
            }
        }

        fun finish() { isOver = true; interrupt(); join(3_000) }

        fun summary(): String {
            fun shares(of: Map<String, Int>) = of.entries.sortedByDescending { it.value }.take(3)
                .joinToString(" ") { "${it.key} (${it.value * 100 / of.values.sum()}%)" }.ifEmpty { "unknown" }
            return "cores ${shares(cores)} | group ${shares(groups)} | in front ${inFront * 100 / maxOf(looks, 1)}% | screen on ${screenOn * 100 / maxOf(looks, 1)}%"
        }
    }
}

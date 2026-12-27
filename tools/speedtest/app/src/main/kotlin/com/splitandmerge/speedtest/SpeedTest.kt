package com.splitandmerge.speedtest

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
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
    val mimeType: String, val bitsPerSecond: Int, val rate: Int, val loops: Int = 2
)

/** How much of the video is done in the run that goes on now. */
object Progress { @Volatile var seconds = 0.0 }

enum class Way(val label: String) {
    TODAY("today"),
    CHIP_FFMPEG("chip only, FFmpeg"),
    CHIP_ANDROID("chip only, Android"),
    CHIP_ANDROID_FASTER("chip only, Android, asked to hurry"),
    CHIP_480("chip only, Android, asked for 480"),
    CHIP_960("chip only, Android, asked for 960"),
    CHIP_MOST("chip only, Android, asked for the most"),
    CHIP_CBR("chip only, Android, asked to hurry, steady size"),
    CHIP_ANDROID_TWICE("chip only, Android, two at once")
}

class SpeedTest(private val context: Context, private val seconds: Int, private val only: String?) {

    private val clips = listOf(
        Clip("1080p H.264", "h264_1080p.mkv", null, "h264_mediacodec", "h264_mediacodec", "video/avc", 8_000_000, 30),
        Clip("1080p AV1", "av1_1080p.mkv", "libdav1d", "av1_mediacodec", "hevc_mediacodec", "video/hevc", 3_000_000, 30, loops = 5),
        Clip("4K H.264", "h264_4k.mkv", null, "h264_mediacodec", "h264_mediacodec", "video/avc", 25_000_000, 24)
    ).filter { only == null || it.name.contains(only, ignoreCase = true) }

    private val dir = File(context.cacheDir, "speed").apply { deleteRecursively(); mkdirs() }
    private val power = context.getSystemService(PowerManager::class.java)
    private val expected = HashMap<Clip, Packets>()

    fun run(work: SpeedTest.() -> Unit) {
        Report.line("PHONE ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, ${Build.HARDWARE}, " +
            "${Runtime.getRuntime().availableProcessors()} cores")
        try { work() } finally { dir.deleteRecursively() }
    }

    fun shortRuns() {
        clips.forEach(::prepare)

        Report.line("PART 1: this app in front")
        pass("front", listOf(Way.TODAY, Way.CHIP_FFMPEG, Way.CHIP_ANDROID, Way.CHIP_ANDROID_FASTER, Way.CHIP_ANDROID_TWICE))

        Report.line("PART 2: Android's Settings in front")
        goBehind()
        pass("behind", listOf(Way.TODAY, Way.CHIP_ANDROID))
    }

    /** A long AV1 video in all six cases: today's way and the chip, each in front, behind another app with this app's small window, and behind it
     * with nothing of this app in sight. An app can only come back to the front by itself while something of it is in sight, so that place is last.
     * The chip goes first in each place, so that the long runs of today's way can't warm the phone for it. */
    fun longRun(length: Int) {
        val need = 3_000_000_000L
        val free = dir.usableSpace
        Report.line("FREE SPACE %.1f GB".format(Locale.ROOT, free / 1e9))
        check(free > need) { "this test needs 3 GB of free space" }
        val long = longClip(length)
        var part = 0
        for (place in listOf("front", "behind, small window", "behind")) {
            when (place) {
                "front" -> if (!MainActivity.isInFront) Report.line("NOTE this app is not in front")
                "behind" -> { comeBack(); goBehind() }
                else -> goBehind(isWindow = true)
            }
            for (way in listOf(Way.CHIP_CBR, Way.TODAY)) {
                Report.line("PART ${++part} of 6: the long video $place, ${way.label}")
                coolDown(length)
                one(place, long, way, isCompared = true, tellEvery = minOf(60, length))
                val isWindow = place == "behind, small window"
                if (isWindow != MainActivity.isSmallWindow) Report.line("NOTE the small window was ${if (isWindow) "closed" else "opened"} during this part")
            }
        }
    }

    private fun longClip(length: Int): Clip {
        val av1 = clips.first { it.name == "1080p AV1" }
        val long = Clip("long 1080p AV1", av1.asset, av1.decoder, av1.chipDecoder, av1.encoder, av1.mimeType, av1.bitsPerSecond, av1.rate, length / 10 + 1)
        prepare(long, length)
        return long
    }

    /** Does counting go wrong when the processor has too much to do? The video is only copied, so all of it is there. */
    fun countTwice(length: Int) {
        val file = source(longClip(length))
        for (isBusy in listOf(false, true)) {
            val isOver = java.util.concurrent.atomic.AtomicBoolean()
            val busy = if (isBusy) List(Runtime.getRuntime().availableProcessors() * 8) {
                kotlin.concurrent.thread(name = "busy") { var x = 0L; while (!isOver.get()) x++ }
            } else emptyList()
            val got = try { packets(file) } finally { isOver.set(true); busy.forEach { it.join() } }
            Report.line("COUNT ${if (isBusy) "with a busy" else "with a free"} processor: ${got.count} from a file, ${got.oldCount} the old way")
        }
        file.delete()
    }

    /** Both ways start at the same heat, as far as 10 minutes can do that. */
    private fun coolDown(length: Int) {
        val began = SystemClock.elapsedRealtime()
        Thread.sleep(minOf(120_000L, length * 1000L))
        while (heat() > 0 && SystemClock.elapsedRealtime() - began < 600_000) Thread.sleep(5_000)
        Report.line("COOLED for ${(SystemClock.elapsedRealtime() - began) / 1000} s | ${state()}")
    }

    private fun state(): String {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        fun number(key: String) = battery?.getIntExtra(key, -1) ?: -1
        val headroom = if (Build.VERSION.SDK_INT >= 30) two(power.getThermalHeadroom(0).toDouble()) else "unknown"
        return "heat ${heat()} | near the limit $headroom | battery ${one(number(BatteryManager.EXTRA_TEMPERATURE) / 10.0)} C, " +
            "${number(BatteryManager.EXTRA_LEVEL)}%, ${if (number(BatteryManager.EXTRA_PLUGGED) > 0) "charging" else "not charging"}"
    }

    private fun goBehind(isWindow: Boolean = false) {
        val open = MainActivity.openAnotherApp
        if (open == null) Report.line("NOTE this app was never in front")
        open?.invoke(isWindow)
        repeat(60) { if (MainActivity.isInFront) Thread.sleep(1_000) }
        // Android moves an app to the slower group a moment after it leaves the screen
        Thread.sleep(10_000)
        if (MainActivity.isInFront) Report.line("NOTE this app is still in front, so the next part is not behind another app")
        if (isWindow != MainActivity.isSmallWindow) Report.line("NOTE the small window is ${if (isWindow) "not there" else "still there"}")
    }

    private fun comeBack() {
        MainActivity.comeBack?.invoke()
        repeat(20) { if (!MainActivity.isInFront) Thread.sleep(500) }
        if (!MainActivity.isInFront) Report.line("NOTE this app did not come back to the front")
    }

    private fun pass(place: String, ways: List<Way>) {
        for (clip in clips) for (way in ways) {
            // Enough to try these on one kind of video
            if (way !in listOf(Way.TODAY, Way.CHIP_ANDROID) && clip != clips.first()) continue
            one(place, clip, way)
            Thread.sleep(4_000)
        }
    }

    private fun prepare(clip: Clip) = prepare(clip, seconds)

    private fun prepare(clip: Clip, seconds: Int) {
        val short = File(dir, "short_${clip.asset}")
        context.assets.open(clip.asset).use { from -> short.outputStream().use { from.copyTo(it) } }
        val limit = if (seconds > 0) arrayOf("-t", seconds.toString()) else emptyArray()
        val code = FFmpegKit.executeWithArguments(
            arrayOf("-nocopyts", "-hide_banner", "-y", "-stream_loop", clip.loops.toString(), "-i", short.path, *limit, "-c", "copy", source(clip).path)
        ).returnCode?.value
        short.delete()
        expected[clip] = packets(source(clip))
        val made = expected.getValue(clip)
        Report.line("CLIP ${clip.name}: ${made.count} pictures, %.1f s, %.1f MB, exit code $code"
            .format(Locale.ROOT, made.count / clip.rate.toDouble(), source(clip).length() / 1e6))
    }

    private fun source(clip: Clip) = File(dir, clip.asset)

    /** Returns how long it took, or null when it failed. */
    private fun one(
        place: String, clip: Clip, way: Way, isCompared: Boolean = place == "front", tellEvery: Int = 0
    ): Double? {
        val made = expected.getValue(clip)
        val isFfmpeg = way == Way.TODAY || way == Way.CHIP_FFMPEG
        val output = File(dir, if (isFfmpeg) "out.ts" else "out.mp4").apply { delete() }
        val second = File(dir, "out2.mp4").apply { delete() }
        val heat = heat()
        val watcher = Watcher(power, tellEvery) { "${way.label} | ${state()}" }.apply { start() }
        Progress.seconds = 0.0
        val cpu = Process.getElapsedCpuTime()
        val began = SystemClock.elapsedRealtime()
        val outcome = runCatching {
            when (way) {
                Way.TODAY, Way.CHIP_FFMPEG -> ffmpeg(if (way == Way.TODAY) today(clip, output) else chip(clip, output), output)
                Way.CHIP_ANDROID -> android(clip, output, null)
                Way.CHIP_480 -> android(clip, output, 480)
                Way.CHIP_960 -> android(clip, output, 960)
                Way.CHIP_MOST -> android(clip, output, MOST)
                Way.CHIP_CBR -> android(clip, output, 240, isSameSizeAlways = true)
                Way.CHIP_ANDROID_FASTER -> android(clip, output, 240)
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
            val same = if (isCompared) similarity(output, source(clip)) else "not checked"
            Report.line("$head | ${one(taken)} s | ${two(length / taken)} times playing speed | $around | " +
                "pictures ${got.count} of ${made.count}, the old count says ${got.oldCount} | longest keyframe gap ${two(got.longestGap)} s | " +
                "${one(output.length() / 1e6)} MB of ${one(source(clip).length() / 1e6)} | similarity $same | $how")
            Report.line("THREADS | ${watcher.threads()}")
        }
        output.delete()
        second.delete()
        return if (outcome.isSuccess) taken else null
    }

    private fun android(clip: Clip, output: File, operatingRate: Int?, isSameSizeAlways: Boolean = false): String =
        ChipOnly.run(source(clip), output, clip.mimeType, clip.bitsPerSecond, Long.MAX_VALUE, operatingRate, isSameSizeAlways) +
            (operatingRate?.let { ", asked for $it" } ?: "")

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
        val session = FFmpegKit.executeWithArgumentsAsync(arguments.toTypedArray(), { done ->
            exit.set(done.returnCode?.value ?: -1)
            end.countDown()
        }, null, { now -> Progress.seconds = now.time / 1000.0 })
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

    /** [oldCount] comes from the session's log, which stops waiting after 5 seconds and then leaves out the rest. */
    class Packets(val count: Int, val longestGap: Double, val oldCount: Int)

    private fun packets(file: File): Packets {
        val ask = arrayOf("-v", "error", "-select_streams", "v:0", "-show_entries", "packet=pts_time,flags", "-of", "csv=p=0")
        val old = rows(FFprobeKit.executeWithArguments(ask + file.path).output.orEmpty()).size
        val list = File(dir, "packets.csv").apply { delete() }
        // FFmpegKit keeps the name after -o for as long as its thread lives
        kotlin.concurrent.thread(name = "count") { FFprobeKit.executeWithArguments(ask + arrayOf("-o", list.path, file.path)) }.join()
        val rows = rows(if (list.exists()) list.readText() else "")
        list.delete()
        val times = rows.map { it[0].toDouble() }
        val keys = rows.filter { it[1].startsWith("K") }.map { it[0].toDouble() }.sorted()
        val ends = keys + listOfNotNull(times.maxOrNull())
        return Packets(rows.size, ends.zipWithNext { a, b -> b - a }.maxOrNull() ?: 0.0, old)
    }

    private fun rows(text: String) = text.lines().map { it.split(",") }.filter { it.size >= 2 && it[0].toDoubleOrNull() != null }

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

    private companion object {
        /** What Android's own guide names for "as fast as it can". */
        const val MOST = 32_767
    }

    /** Which cores Android lets this app use while a run goes on, and whether it really was where it should be. */
    class Watcher(private val power: PowerManager, private val tellEvery: Int, private val state: () -> String) : Thread("watcher") {
        @Volatile private var isOver = false
        private val cores = TreeMap<String, Int>()
        private val groups = TreeMap<String, Int>()
        private var looks = 0
        private var inFront = 0
        private var screenOn = 0
        /** Per thread: its name, what it had used before this run, and what it has used now, in hundredths of a second. */
        private val used = HashMap<String, Triple<String, Long, Long>>()

        override fun run() {
            val began = SystemClock.elapsedRealtime()
            var told = began
            var doneThen = 0.0
            while (!isOver) {
                val now = SystemClock.elapsedRealtime()
                if (tellEvery > 0 && now - told >= tellEvery * 1000) {
                    val done = Progress.seconds
                    Report.line("AFTER %d s | %.0f s of video done | %.2f times playing speed since the last line | %s | group %s".format(
                        Locale.ROOT, (now - began) / 1000, done, (done - doneThen) * 1000 / (now - told), state(),
                        runCatching { File("/proc/self/cpuset").readText().trim() }.getOrDefault("unknown")))
                    told = now
                    doneThen = done
                }
                looks++
                if (MainActivity.isInFront) inFront++
                if (power.isInteractive) screenOn++
                File("/proc/self/task").list().orEmpty().forEach { task ->
                    runCatching {
                        val stat = File("/proc/self/task/$task/stat").readText()
                        val name = stat.substringAfter("(").substringBeforeLast(")")
                        val numbers = stat.substringAfterLast(") ").split(" ")
                        val now = numbers[11].toLong() + numbers[12].toLong()
                        used[task] = Triple(name, used[task]?.second ?: if (looks == 1) now else 0L, now)
                    }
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

        fun threads() = used.values.groupBy { it.first.replace(Regex("[0-9]+"), "#") }
            .map { (name, all) -> name to all.sumOf { it.third - it.second } / 100.0 }.filter { it.second >= 0.1 }
            .sortedByDescending { it.second }.take(12).joinToString(", ") { "${it.first} %.1f s".format(Locale.ROOT, it.second) }

        fun summary(): String {
            fun shares(of: Map<String, Int>) = of.entries.sortedByDescending { it.value }.take(3)
                .joinToString(" ") { "${it.key} (${it.value * 100 / of.values.sum()}%)" }.ifEmpty { "unknown" }
            return "cores ${shares(cores)} | group ${shares(groups)} | in front ${inFront * 100 / maxOf(looks, 1)}% | screen on ${screenOn * 100 / maxOf(looks, 1)}%"
        }
    }
}

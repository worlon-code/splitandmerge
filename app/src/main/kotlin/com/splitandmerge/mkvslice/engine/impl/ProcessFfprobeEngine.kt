package com.splitandmerge.mkvslice.engine.impl

import com.antonkarpenko.ffmpegkit.FFmpegKit
import com.antonkarpenko.ffmpegkit.FFprobeKit
import com.antonkarpenko.ffmpegkit.FFprobeSession
import com.antonkarpenko.ffmpegkit.Level
import com.splitandmerge.mkvslice.engine.ChapterInfo
import com.splitandmerge.mkvslice.engine.EngineError
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.engine.FormatInfo
import com.splitandmerge.mkvslice.engine.Keyframe
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import com.splitandmerge.mkvslice.util.log.UriRedactor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import timber.log.Timber

import java.util.Locale
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.math.roundToInt

import android.content.Context

@Singleton
class ProcessFfprobeEngine @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: Context
) : FfprobeEngine {

    /**
     * Runs ffprobe and waits for it. Reading the keyframes of a large file takes minutes, so the
     * wait has to end when the job is cancelled.
     *
     * Each run has a thread of its own. FFmpegKit keeps the name after `-o` for as long as the thread
     * lives, and the next run with `-o` on the same thread fails.
     *
     * Never pass `-v` here. FFmpegKit has one log level for the whole app, so with `-v error` a job that
     * runs at the same time stops telling how far it is, and Smooth seeking then takes it for stuck.
     */
    private suspend fun run(vararg args: String): FFprobeSession = suspendCancellableCoroutine { cont ->
        val ownThread = Executors.newSingleThreadExecutor()
        val session = FFprobeKit.executeWithArgumentsAsync(arrayOf(*args), { finished ->
            if (cont.isActive) cont.resume(finished)
        }, ownThread)
        ownThread.shutdown() // after this run
        cont.invokeOnCancellation {
            Timber.tag("ENGINE").d("cancel ffprobe sessionId=%d", session.sessionId)
            FFmpegKit.cancel(session.sessionId)
        }
    }

    override suspend fun probe(uri: String): ProbeResult = withContext(Dispatchers.IO) {
        val resolvedUri = FfmpegInput.pathOf(context, uri)
        // Read ffprobe's JSON straight from the session output. We deliberately do NOT use
        // "-o <file>": that needs free space in cacheDir, which can be exhausted after a large
        // split job, making the write silently fail and yield no JSON. parseFfprobeJson()
        // strips any interleaved libav log lines (e.g. "[eac3 @ 0x...]"), so reading the
        // possibly log-polluted session output is sufficient and no disk dependency.
        Timber.tag("ENGINE").d("ffprobe probe: %s", UriRedactor.redact(uri))
        val session = run(
            "-hide_banner",
            "-show_format", "-show_streams", "-show_chapters",
            "-print_format", "json",
            resolvedUri
        )
        // What ffprobe prints itself, without what the libraries note about the file
        val printed = session.allLogs.orEmpty().filter { it.level == Level.AV_LOG_STDERR }.joinToString("") { it.message.orEmpty() }
        val output = printed.trim().ifEmpty { null }
            ?: session.allLogsAsString?.trim()?.ifEmpty { null }
            ?: throw EngineError.NotAVideo()
        try {
            parseFfprobeJson(output)
        } catch (e: RuntimeException) {
            // No usable JSON in the output means that ffprobe could not read the file. Log the
            // real ffprobe return code + output head so the underlying cause is visible.
            Timber.tag("ENGINE").e(
                "ffprobe produced no JSON for %s (rc=%s). Output head: %s",
                UriRedactor.redact(uri), session.returnCode,
                UriRedactor.redact(session.allLogsAsString?.take(800)?.trim().orEmpty())
            )
            throw EngineError.NotAVideo()
        }
    }

    override suspend fun probeForEncoding(uri: String): ProbeResult {
        val probe = probe(uri)
        // FFmpegKit's ffprobe leaves these out of its JSON, and only names them when it describes the file
        val description = run("-hide_banner", FfmpegInput.pathOf(context, uri)).allLogsAsString.orEmpty()
        return withPictureNotes(probe, description)
    }

    override suspend fun keyframes(uri: String): List<Keyframe> = readKeyframes(uri, emptyList())

    override suspend fun keyframesWithin(uri: String, spans: List<ClosedFloatingPointRange<Double>>): List<Keyframe> {
        val intervals = spans.joinToString(",") { "%.3f%%%.3f".format(Locale.ROOT, it.start, it.endInclusive) }
        return readKeyframes(uri, listOf("-read_intervals", intervals))
    }

    private suspend fun readKeyframes(uri: String, which: List<String>): List<Keyframe> =
            withContext(Dispatchers.IO) {
        val resolvedUri = FfmpegInput.pathOf(context, uri)
        // Use -show_packets instead of -show_frames -skip_frame nokey.
        // -show_frames requires full frame decoding which hangs on large files (4.5GB+).
        // -show_packets reads packet headers only — instant even for 50GB files.
        // Output format: "pts_time,pos,flags" — keyframes have 'K' in the flags field.
        Timber.tag("ENGINE").d("ffprobe keyframes: %s", UriRedactor.redact(uri))
        // A long video has hundreds of thousands of lines, so they don't go through the session's log.
        val reader = KeyframeReader()
        val session = FfprobePipe.read(context, reader::accept) { pipe ->
            run(
                "-hide_banner",
                "-select_streams", "V:0", // capital: a cover is a video track too, and it can come first
                *which.toTypedArray(),
                "-show_packets", "-show_entries", "packet=pts_time,pos,flags",
                "-of", "csv=p=0",
                "-o", pipe,
                resolvedUri
            )
        }
        val keyframes = reader.keyframes()
        if (keyframes.isEmpty()) {
            Timber.tag("ENGINE").e(
                "ffprobe found no keyframes in %s (rc=%s): %s", UriRedactor.redact(uri), session.returnCode,
                UriRedactor.redact(session.allLogsAsString?.take(800)?.trim().orEmpty())
            )
        }
        Timber.tag("ENGINE").d("ffprobe found %d keyframes for %s", keyframes.size, UriRedactor.redact(uri))
        keyframes
    }
}

// ??? JSON parsing (pure, no Android deps — unit-testable)
/////////////////

private val probeJson = Json { ignoreUnknownKeys = true }

/**
 * Matches a single ffmpeg/libav log line, e.g.
 *   "[eac3 @ 0xb400007193dd5800] incomplete frame"
 *   "[matroska,webm @ 0xb400007219e000] Could not find codec parameters"
 * The line must START with '[' (after optional whitespace) and contain "@ 0x<hex>]",
 * so it never matches a real ffprobe JSON line (those start with '"' or '{').
 */
private val FFMPEG_LOG_LINE = Regex("""^\s*\[.*@\s*0x[0-9a-fA-F]+].*$""")

/**
 * Parses ffprobe `-print_format json` output into a [ProbeResult].
 *
 * Defensive against log-line pollution: ffmpeg-kit can interleave libav log lines into
 * the captured output (this was the root cause of "Failed to probe file" / "Failed to
 * load merge result" crashes on files with E-AC3 audio or large Matroska files). Any such
 * line is stripped before parsing. The primary defense is writing JSON to a file via `-o`;
 * this is the belt-and-suspenders second layer.
 *
 * @throws IllegalArgumentException if no JSON object is present after stripping log lines.
 */
internal fun parseFfprobeJson(raw: String): ProbeResult {
    val cleaned = raw.lineSequence()
            .filterNot { FFMPEG_LOG_LINE.matches(it) }
            .joinToString("\n")
    val start = cleaned.indexOf('{')
    require(start >= 0) { "No JSON object found in ffprobe output" }
    val jsonStr = cleaned.substring(start)

    val root = probeJson.parseToJsonElement(jsonStr).jsonObject
    val fmt = root["format"]?.jsonObject
            ?: error("No 'format' key in ffprobe output")
    val streams = root["streams"]?.jsonArray?.map {
        parseStream(it.jsonObject)
    } ?: emptyList()

    val format = FormatInfo(
        filename    = fmt["filename"]?.jsonPrimitive?.content ?: "",
        nbStreams   = fmt["nb_streams"]?.jsonPrimitive?.int ?: 0,
        formatName  = fmt["format_name"]?.jsonPrimitive?.content ?: "",
        durationSeconds =
                fmt["duration"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0,
        sizeBytes   = fmt["size"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L,
        bitRate     =
                fmt["bit_rate"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L,
        startTime   = fmt["start_time"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0,
        tags        = tagsOf(fmt)
    )
    val chapters = root["chapters"]?.jsonArray?.mapNotNull { parseChapter(it.jsonObject) } ?: emptyList()
    return ProbeResult(format = format, streams = streams, chapters = chapters)
}

private fun tagsOf(o: JsonObject): Map<String, String> =
    o["tags"]?.jsonObject?.entries?.associate { (k, v) -> k to v.jsonPrimitive.content } ?: emptyMap()

private fun parseChapter(c: JsonObject): ChapterInfo? {
    val start = c["start_time"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return null
    val end = c["end_time"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return null
    return ChapterInfo(start, end, tagsOf(c)["title"])
}

/** "00:01:02.345000000", the way Matroska writes a track's length, in seconds. */
private fun parseClock(value: String): Double? {
    val fields = value.trim().split(":")
    if (fields.size != 3) return null
    val h = fields[0].toIntOrNull() ?: return null
    val m = fields[1].toIntOrNull() ?: return null
    val sec = fields[2].toDoubleOrNull() ?: return null
    return h * 3600 + m * 60 + sec
}

/** "30000/1001", the way FFmpeg writes a frame rate. "0/0" means that it isn't known. */
private fun parseRate(value: String?): Double? {
    val (top, bottom) = value?.split("/")?.map { it.toDoubleOrNull() }?.takeIf { it.size == 2 } ?: return null
    return if (top == null || bottom == null || top <= 0.0 || bottom <= 0.0) null else top / bottom
}

/** "16:11", the way FFmpeg writes the shape of a picture. "0:1" means that it isn't known. */
private fun parseRatio(value: String?): Double? {
    val (across, down) = value?.split(":")?.map { it.toDoubleOrNull() }?.takeIf { it.size == 2 } ?: return null
    return if (across == null || down == null || across <= 0.0 || down <= 0.0) null else across / down
}

private fun parseStream(s: JsonObject): StreamInfo {
    val disposition = s["disposition"]?.jsonObject
            ?.entries
            ?.associate { (k, v) -> k to (v.jsonPrimitive.content.toIntOrNull() ?: 0) }
            ?: emptyMap()

    val tags = tagsOf(s)
    fun tag(name: String) = tags.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
    fun seconds(name: String) = s[name]?.jsonPrimitive?.content?.toDoubleOrNull()

    val startTime = seconds("start_time")
    // Matroska has no length per track, only a tag with the time at which the track ends
    val endTime = seconds("duration")?.let { (startTime ?: 0.0) + it }
            ?: tag("DURATION")?.let { parseClock(it) }
    return StreamInfo(
        index      = s["index"]?.jsonPrimitive?.int ?: 0,
        codecType  = s["codec_type"]?.jsonPrimitive?.content ?: "",
        codecName  = s["codec_name"]?.jsonPrimitive?.content ?: "",
        profile    = s["profile"]?.jsonPrimitive?.content,
        width      = s["width"]?.jsonPrimitive?.content?.toIntOrNull(),
        height     = s["height"]?.jsonPrimitive?.content?.toIntOrNull(),
        channels   = s["channels"]?.jsonPrimitive?.content?.toIntOrNull(),
        sampleRate = s["sample_rate"]?.jsonPrimitive?.content,
        language   = tag("language"),
        title      = tag("title"),
        disposition = disposition,
        startTime  = startTime,
        endTime    = endTime,
        attachmentName     = tag("filename"),
        attachmentMimeType = tag("mimetype"),
        frameRate  = parseRate(s["avg_frame_rate"]?.jsonPrimitive?.content)
                ?: parseRate(s["r_frame_rate"]?.jsonPrimitive?.content),
        measuredFrameRate = parseRate(s["r_frame_rate"]?.jsonPrimitive?.content),
        pixelFormat = s["pix_fmt"]?.jsonPrimitive?.content,
        // Matroska has no rate per track, only a tag that some programs write
        bitRate = (s["bit_rate"]?.jsonPrimitive?.content ?: tag("BPS") ?: tag("BPS-eng"))?.toLongOrNull()?.takeIf { it > 0 },
        colorTransfer = s["color_transfer"]?.jsonPrimitive?.content,
        fieldOrder = s["field_order"]?.jsonPrimitive?.content,
        displayAspect = s["display_aspect_ratio"]?.jsonPrimitive?.content
                ?.takeIf { s["sample_aspect_ratio"]?.jsonPrimitive?.content.let { ratio -> parseRatio(ratio) != null && ratio != "1:1" } }
                ?.takeIf { parseRatio(it) != null },
        isStereo3d = tag("stereo_mode").let { it != null && it != "mono" }
    )
}

/**
 * Adds what FFmpeg's description of the file says below each track, for example:
 * ```
 *   Stream #0:0[0x1](und): Video: h264 ...
 *     Side data:
 *       Display Matrix: rotation of -90.00 degrees
 * ```
 */
internal fun withPictureNotes(probe: ProbeResult, description: String): ProbeResult {
    val notes = mutableMapOf<Int, MutableList<String>>()
    var track: Int? = null
    var isInNotes = false
    description.lines().map { it.trim() }.forEach { line ->
        val start = TRACK_LINE.find(line)
        when {
            start != null -> { track = start.groupValues[1].toInt(); isInNotes = false }
            line.startsWith("Side data:") -> isInNotes = true
            isInNotes -> track?.let { notes.getOrPut(it) { mutableListOf() }.add(line) }
        }
    }
    return probe.copy(streams = probe.streams.map { stream ->
        val own = notes[stream.index] ?: return@map stream
        stream.copy(
            rotation = own.firstNotNullOfOrNull { TURNED.find(it) }?.groupValues?.get(1)?.toDoubleOrNull()?.roundToInt() ?: 0,
            isDolbyVision = own.any { it.startsWith("DOVI configuration record") },
            isStereo3d = stream.isStereo3d || own.any { THREE_D.containsMatchIn(it) }
        )
    })
}

private val TRACK_LINE = Regex("""^Stream #\d+:(\d+)""")
// FFmpeg 8.1 writes "Display Matrix" and "Stereo 3D", where 8.0 wrote "displaymatrix" and "stereo3d"
private val TURNED = Regex("""^display ?matrix: rotation of (-?[\d.]+) degrees""", RegexOption.IGNORE_CASE)
private val THREE_D = Regex("""^stereo ?3d: (?!2D)""", RegexOption.IGNORE_CASE)

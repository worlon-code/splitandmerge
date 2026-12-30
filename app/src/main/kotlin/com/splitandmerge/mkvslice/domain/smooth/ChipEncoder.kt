package com.splitandmerge.mkvslice.domain.smooth

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecInfo.EncoderCapabilities
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Surface
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToLong

/**
 * Encodes a video's picture on the video chip alone: the decoder hands each picture straight to the encoder,
 * and the processor never copies one. FFmpeg can't do this. Behind another app the processor gets slower, which
 * costs this way less than the other (`AI/ENGINE.md`). The file is the same kind that [SmoothCommand.encodePicture] makes.
 */
class ChipEncoder @Inject constructor(@ApplicationContext private val context: Context) {

    /** The phone's own decoder for a picture, or null. A test on an emulator uses what is there. */
    internal var decoderFor: (mimeType: String, video: StreamInfo) -> String? = { mimeType, video ->
        ChipDecoder.name(mimeType, video.width ?: 0, video.height ?: 0)
    }

    // For the trial of this branch only
    internal var part: LongRange? = null
    internal var change: MediaFormat.() -> Unit = {}
    internal var takenAs = ""
    internal val bytesRead get() = read.get()
    private val read = java.util.concurrent.atomic.AtomicLong()

    /** Whether this way can take the video. Everything that it would not carry over exactly goes the other way. */
    fun canTake(probe: ProbeResult): Boolean {
        val video = SmoothCommand.mainVideo(probe.streams)
        val mimeType = MIME_TYPES[video.codecName] ?: return false
        val problem = when {
            video.pixelFormat !in PLAIN -> "its pictures are stored as ${video.pixelFormat}"
            video.rotation != 0 -> "a player has to turn it"
            video.startTime == null || video.startTime < 0 -> "it doesn't say when it starts"
            SmoothCommand.rateToldToEncoder(video) == null -> "its frame rate is not known"
            decoderFor(mimeType, video) == null -> "the phone has no chip for ${video.codecName} at this size"
            else -> return true
        }
        Timber.i("Not on the chip alone: %s", problem)
        return false
    }

    /**
     * Writes the picture of the video at [sourceUri] to [output]. Throws when the chip can't do it or loses
     * pictures. [onProgress] gets the seconds of video that are done, and how much faster than playing it goes.
     */
    suspend fun encode(
        sourceUri: String, probe: ProbeResult, way: SmoothWay, output: File,
        onProgress: suspend (seconds: Double, speed: Double) -> Unit
    ) = withContext(Dispatchers.IO) {
        var written = false
        try {
            run(sourceUri, probe, way, output, hurry = true) { seconds, speed -> written = true; onProgress(seconds, speed) }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            // Some chips refuse a speed that they can't reach. They do so before the first picture
            if (written) throw e
            Timber.w(e, "The chip did not start, so it is asked again without a speed")
            run(sourceUri, probe, way, output, hurry = false, onProgress)
        }
    }

    private suspend fun run(
        sourceUri: String, probe: ProbeResult, way: SmoothWay, output: File, hurry: Boolean,
        onProgress: suspend (seconds: Double, speed: Double) -> Unit
    ) {
        val video = SmoothCommand.mainVideo(probe.streams)
        val mimeType = MIME_TYPES.getValue(video.codecName)
        val shiftUs = (video.startTime!! * 1e6).roundToLong() - firstTimeUs(sourceUri, video, mimeType)
        if (shiftUs != 0L) Timber.i("Android's times are moved by %d ms", shiftUs / 1000)

        val problem = AtomicReference<Throwable>()
        val threads = mutableListOf<Thread>()
        var extractor: MediaExtractor? = null
        var encoder: MediaCodec? = null
        var decoder: MediaCodec? = null
        var window: Surface? = null
        val pipe = Pipe(problem)
        try {
            val source = open(sourceUri).also { extractor = it }
            val format = source.pick(video, mimeType)
            // Without this, Android may leave out pictures that come faster than they can be shown
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) format.setInteger(MediaFormat.KEY_ALLOW_FRAME_DROP, 0)
            if (hurry) format.askToHurry()

            val enc = MediaCodec.createEncoderByType(way.codec.mimeType).also { encoder = it }
            enc.configure(encoderFormat(format, video, way, hurry, enc.canKeepSize(way)).apply(change), null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = enc.createInputSurface().also { window = it }
            takenAs = enc.name + " " + enc.inputFormat + " OUT " + enc.outputFormat
            enc.start()
            val dec = MediaCodec.createByCodecName(decoderFor(mimeType, video)!!).also { decoder = it }
            dec.configure(format, surface, null, 0)
            dec.start()
            Timber.i("The chip alone: %s to %s%s", dec.name, enc.name, if (hurry) ", asked to hurry" else "")

            part?.let { source.seekTo(it.first, MediaExtractor.SEEK_TO_PREVIOUS_SYNC) }
            val endUs = part?.last ?: Long.MAX_VALUE
            read.set(0)
            threads += pipe.start("smooth-feed") { feed(source, dec, endUs, read) }
            threads += pipe.start("smooth-hand-over") { handOver(dec, enc) }
            val written = output.outputStream().buffered(WRITE_BUFFER).use { out ->
                write(enc, TsWriter(out, way.codec), pipe, probe, shiftUs, onProgress)
            }
            val lost = pipe.fed.get() - written
            Timber.i("%d pictures went in and %d came out", pipe.fed.get(), written)
            // A video that was cut can end in a picture that no decoder can show
            check(abs(lost) <= MAY_BE_LOST) { "$lost pictures were lost" }
        } catch (e: Throwable) {
            problem.compareAndSet(null, e)
            throw e
        } finally {
            // Both look at the problem several times a second
            problem.compareAndSet(null, IllegalStateException("The work is done"))
            threads.forEach { it.join(THREAD_END_MS) }
            runCatching { decoder?.release() }
            runCatching { encoder?.release() }
            window?.release()
            extractor?.release()
        }
    }

    /** The two threads that keep the chip busy. Each ends by itself, or when there is a [problem]. */
    private class Pipe(private val problem: AtomicReference<Throwable>) {
        val fed = AtomicInteger()

        fun start(name: String, work: Pipe.() -> Unit): Thread =
            thread(name = name) { try { work() } catch (e: Throwable) { problem.compareAndSet(null, e) } }

        fun goesOn() = problem.get() == null

        fun throwProblem() { problem.get()?.let { throw IllegalStateException("The chip stopped: $it", it) } }

        fun feed(source: MediaExtractor, dec: MediaCodec, endUs: Long, read: java.util.concurrent.atomic.AtomicLong) {
            while (goesOn()) {
                val index = dec.dequeueInputBuffer(WAIT_US)
                if (index < 0) continue
                val size = if (source.sampleTime > endUs) -1 else source.readSampleData(dec.getInputBuffer(index)!!, 0)
                if (size > 0) read.addAndGet(size.toLong())
                if (size < 0) {
                    dec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    return
                }
                dec.queueInputBuffer(index, 0, size, source.sampleTime, 0)
                fed.incrementAndGet()
                source.advance()
            }
        }

        fun handOver(dec: MediaCodec, enc: MediaCodec) {
            val info = MediaCodec.BufferInfo()
            while (goesOn()) {
                val index = dec.dequeueOutputBuffer(info, WAIT_US)
                if (index < 0) continue
                val isLast = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                if (info.size > 0 || !isLast) {
                    // The encoder takes this as the picture's time
                    dec.releaseOutputBuffer(index, info.presentationTimeUs * 1000)
                } else {
                    dec.releaseOutputBuffer(index, false)
                }
                if (isLast) {
                    enc.signalEndOfInputStream()
                    return
                }
            }
        }
    }

    /** Takes the new pictures from the encoder until the last one. Returns how many there were. */
    private suspend fun write(
        enc: MediaCodec, writer: TsWriter, pipe: Pipe, probe: ProbeResult, shiftUs: Long,
        onProgress: suspend (seconds: Double, speed: Double) -> Unit
    ): Int {
        val startUs = (SmoothCommand.mainVideo(probe.streams).startTime!! * 1e6).roundToLong()
        val length = probe.format.durationSeconds
        val began = SystemClock.elapsedRealtime()
        var lastMove = began
        var lastTold = began
        var lastKeyframeUs = Long.MIN_VALUE
        var headers: ByteArray? = null
        var count = 0
        val info = MediaCodec.BufferInfo()
        while (true) {
            currentCoroutineContext().ensureActive()
            pipe.throwProblem()
            val index = enc.dequeueOutputBuffer(info, WAIT_US)
            val now = SystemClock.elapsedRealtime()
            if (index < 0) {
                check(now - lastMove < STUCK_MS) { "The chip stopped answering" }
                continue
            }
            lastMove = now
            val data = enc.getOutputBuffer(index)!!
            data.position(info.offset).limit(info.offset + info.size)
            if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                headers = ByteArray(info.size).also { data.get(it) }
            } else if (info.size > 0) {
                val isKeyframe = info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME != 0
                val timeUs = info.presentationTimeUs + shiftUs
                writer.write(data, timeUs.coerceAtLeast(0), isKeyframe, headers.takeIf { isKeyframe })
                count++
                if (isKeyframe) {
                    lastKeyframeUs = timeUs
                } else if (timeUs - lastKeyframeUs > KEYFRAME_LATE_US) {
                    // An encoder counts pictures. When some are far apart, it is told
                    enc.setParameters(Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0) })
                    lastKeyframeUs = timeUs
                }
                if (now - lastTold >= TELL_MS) {
                    lastTold = now
                    val seconds = ((timeUs - startUs) / 1e6).coerceIn(0.0, length)
                    onProgress(seconds, seconds * 1000 / (now - began))
                }
            }
            enc.releaseOutputBuffer(index, false)
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return count
        }
    }

    private fun encoderFormat(source: MediaFormat, video: StreamInfo, way: SmoothWay, hurry: Boolean, canKeepSize: Boolean): MediaFormat =
        MediaFormat.createVideoFormat(way.codec.mimeType, video.width!!, video.height!!).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, way.bitsPerSecond.toInt())
            setInteger(MediaFormat.KEY_FRAME_RATE, ceil(SmoothCommand.rateToldToEncoder(video)!!).toInt())
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, SmoothCommand.KEYFRAME_SECONDS)
            // The other way of encoding has none either: they need decoding times, which Android doesn't tell
            setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
            listOf(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.KEY_COLOR_RANGE).forEach {
                if (source.containsKey(it)) setInteger(it, source.getInteger(it))
            }
            // Left to itself, a Galaxy S21 FE made files that were 20% larger than asked for
            if (canKeepSize) setInteger(MediaFormat.KEY_BITRATE_MODE, EncoderCapabilities.BITRATE_MODE_CBR)
            if (hurry) askToHurry()
        }

    private fun MediaCodec.canKeepSize(way: SmoothWay): Boolean = runCatching {
        codecInfo.getCapabilitiesForType(way.codec.mimeType).encoderCapabilities
            .isBitrateModeSupported(EncoderCapabilities.BITRATE_MODE_CBR)
    }.getOrDefault(false)

    /** Otherwise the chip takes it for a video that is being watched, and saves power. */
    private fun MediaFormat.askToHurry() {
        setInteger(MediaFormat.KEY_OPERATING_RATE, PICTURES_PER_SECOND)
        setInteger(MediaFormat.KEY_PRIORITY, 1)
    }

    private fun open(uri: String): MediaExtractor {
        val extractor = MediaExtractor()
        try {
            if (Uri.parse(uri).scheme == null) extractor.setDataSource(uri) else extractor.setDataSource(context, Uri.parse(uri), null)
            return extractor
        } catch (e: Exception) {
            extractor.release()
            throw e
        }
    }

    /** Chooses the track that FFmpeg calls [video], and returns what Android knows about it. */
    private fun MediaExtractor.pick(video: StreamInfo, mimeType: String): MediaFormat {
        val track = (0 until trackCount).firstOrNull {
            val format = getTrackFormat(it)
            format.getString(MediaFormat.KEY_MIME) == mimeType &&
                format.getInteger(MediaFormat.KEY_WIDTH) == video.width && format.getInteger(MediaFormat.KEY_HEIGHT) == video.height
        }
        checkNotNull(track) { "Android does not find the picture in this file" }
        selectTrack(track)
        return getTrackFormat(track)
    }

    /**
     * When the first picture is shown, as Android counts. In some files that is not what FFmpeg says, which
     * reads the sound, and the two have to go together.
     */
    private fun firstTimeUs(uri: String, video: StreamInfo, mimeType: String): Long {
        val extractor = open(uri)
        try {
            extractor.pick(video, mimeType)
            var first = Long.MAX_VALUE
            // Pictures are not stored in the order in which they are shown
            for (i in 1..PICTURES_TO_LOOK_AT) {
                if (extractor.sampleTime < 0) break
                first = minOf(first, extractor.sampleTime)
                extractor.advance()
            }
            check(first != Long.MAX_VALUE) { "Android finds no pictures in this file" }
            return first
        } finally {
            extractor.release()
        }
    }

    private companion object {
        val MIME_TYPES = mapOf(
            "av1" to MediaFormat.MIMETYPE_VIDEO_AV1, "hevc" to MediaFormat.MIMETYPE_VIDEO_HEVC,
            "h264" to MediaFormat.MIMETYPE_VIDEO_AVC, "vp9" to MediaFormat.MIMETYPE_VIDEO_VP9
        )
        val PLAIN = setOf("yuv420p", "nv12")

        /** On a Galaxy S21 FE, 240 doubled the speed, and more than 240 gave no more. */
        const val PICTURES_PER_SECOND = 240
        const val WAIT_US = 10_000L
        const val STUCK_MS = 120_000L
        const val TELL_MS = 500L
        const val THREAD_END_MS = 2_000L
        const val KEYFRAME_LATE_US = 1_100_000L
        const val MAY_BE_LOST = 5
        const val PICTURES_TO_LOOK_AT = 32
        const val WRITE_BUFFER = 1 shl 20
    }
}

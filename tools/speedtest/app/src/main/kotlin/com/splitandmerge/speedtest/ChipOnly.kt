package com.splitandmerge.speedtest

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.SystemClock
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/** Android's own decoder hands every picture straight to Android's own encoder. The processor never sees one. */
object ChipOnly {
    private const val WAIT_US = 10_000L
    private const val STUCK_MS = 30_000L

    /** Returns the names of the decoder and the encoder that Android picked. */
    fun run(source: File, output: File, mimeType: String, bitsPerSecond: Int, limitUs: Long, operatingRate: Int?,
        isSameSizeAlways: Boolean = false): String {
        val extractor = MediaExtractor().apply { setDataSource(source.path) }
        val track = (0 until extractor.trackCount).first {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/")
        }
        extractor.selectTrack(track)
        val format = extractor.getTrackFormat(track)
        val rate = if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) format.getInteger(MediaFormat.KEY_FRAME_RATE) else 30

        val wanted = MediaFormat.createVideoFormat(
            mimeType, format.getInteger(MediaFormat.KEY_WIDTH), format.getInteger(MediaFormat.KEY_HEIGHT)
        ).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitsPerSecond)
            setInteger(MediaFormat.KEY_FRAME_RATE, rate)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
            operatingRate?.let { setInteger(MediaFormat.KEY_OPERATING_RATE, it); setInteger(MediaFormat.KEY_PRIORITY, 1) }
            if (isSameSizeAlways) setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR)
        }
        // Without this, Android may leave out pictures that come faster than they can be shown
        if (Build.VERSION.SDK_INT >= 31) format.setInteger(MediaFormat.KEY_ALLOW_FRAME_DROP, 0)
        operatingRate?.let { format.setInteger(MediaFormat.KEY_OPERATING_RATE, it); format.setInteger(MediaFormat.KEY_PRIORITY, 1) }

        var encoder: MediaCodec? = null
        var decoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        val problem = AtomicReference<Throwable>()
        val threads = mutableListOf<Thread>()
        try {
            val enc = MediaCodec.createEncoderByType(mimeType).also { encoder = it }
            enc.configure(wanted, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = enc.createInputSurface()
            enc.start()
            val dec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!).also { decoder = it }
            dec.configure(format, surface, null, 0)
            dec.start()
            val names = "${dec.name} to ${enc.name}"
            fun worker(name: String, work: () -> Unit) {
                threads += thread(name = name) { try { work() } catch (e: Throwable) { problem.compareAndSet(null, e) } }
            }

            worker("feed") {
                while (problem.get() == null) {
                    val index = dec.dequeueInputBuffer(WAIT_US)
                    if (index < 0) continue
                    val size = extractor.readSampleData(dec.getInputBuffer(index)!!, 0)
                    if (size < 0 || extractor.sampleTime >= limitUs) {
                        dec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        break
                    }
                    dec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                    extractor.advance()
                }
            }
            worker("hand-over") {
                val info = MediaCodec.BufferInfo()
                while (problem.get() == null) {
                    val index = dec.dequeueOutputBuffer(info, WAIT_US)
                    if (index < 0) continue
                    if (info.size > 0) {
                        // The encoder takes this as the picture's time
                        dec.releaseOutputBuffer(index, info.presentationTimeUs * 1000)
                    } else {
                        dec.releaseOutputBuffer(index, false)
                    }
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        enc.signalEndOfInputStream()
                        break
                    }
                }
            }

            val mux = MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4).also { muxer = it }
            var trackOut = -1
            var lastMove = SystemClock.elapsedRealtime()
            val info = MediaCodec.BufferInfo()
            while (true) {
                problem.get()?.let { throw it }
                val index = enc.dequeueOutputBuffer(info, WAIT_US)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    trackOut = mux.addTrack(enc.outputFormat)
                    mux.start()
                }
                if (index < 0) {
                    check(SystemClock.elapsedRealtime() - lastMove < STUCK_MS) { "nothing came out for 30 seconds" }
                    continue
                }
                lastMove = SystemClock.elapsedRealtime()
                val isSettings = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                if (info.size > 0 && !isSettings) {
                    mux.writeSampleData(trackOut, enc.getOutputBuffer(index)!!, info)
                    Progress.seconds = info.presentationTimeUs / 1e6
                }
                enc.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
            mux.stop()
            return names
        } catch (e: Throwable) {
            problem.compareAndSet(null, e)
            throw e
        } finally {
            threads.forEach { it.join(2_000) }
            runCatching { decoder?.release() }
            runCatching { encoder?.release() }
            runCatching { muxer?.release() }
            extractor.release()
        }
    }
}

package com.splitandmerge.mkvslice.engine

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.antonkarpenko.ffmpegkit.FFmpegKit
import com.antonkarpenko.ffmpegkit.ReturnCode
import com.splitandmerge.mkvslice.engine.impl.ProcessFfmpegEngine
import com.splitandmerge.mkvslice.engine.impl.ProcessFfprobeEngine
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Five hours of tiny pictures: 432,000 of them, with a keyframe every 2 seconds. */
@RunWith(AndroidJUnit4::class)
class LongVideoTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "long-video-test")
    private val video = File(dir, "long.mkv")
    private val engine = ProcessFfprobeEngine(context)

    @Before
    fun setUp() {
        dir.mkdirs()
        val short = File(dir, "short.mkv")
        ffmpeg(
            "-f", "lavfi", "-i", "testsrc2=size=128x72:rate=24:duration=600",
            "-c:v", "mpeg4", "-g", "48", "-bf", "0", "-sc_threshold", "1000000000", short.path
        )
        ffmpeg("-stream_loop", "29", "-i", short.path, "-map", "0", "-c", "copy", video.path)
    }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun everyKeyframeOfALongVideoIsFound() = runBlocking {
        // Several in a row, as when several videos are split
        repeat(4) {
            val times = withTimeout(120_000) { engine.keyframes(video.path) }.map { it.time }
            assertEquals(9000, times.size)
            assertEquals(0.0, times.first(), 0.1)
            assertTrue("a gap", times.zipWithNext().all { (a, b) -> b - a in 1.9..2.1 })
        }
    }

    @Test
    fun readingCanBeStoppedAndStartedAgain() = runBlocking {
        repeat(3) {
            assertNull(withTimeoutOrNull(50) { engine.keyframes(video.path) })
        }
        assertEquals(9000, withTimeout(120_000) { engine.keyframes(video.path) }.size)
        val left = context.cacheDir.listFiles().orEmpty().filter { it.isDirectory && it.name.startsWith("ffprobe-") }
        assertEquals(emptyList<File>(), left)
    }

    @Test
    fun manyVideosCanBeReadOneAfterAnother() = runBlocking {
        val short = File(dir, "short.mkv")
        // FFmpegKit has ten threads. What one run leaves behind on its thread must not break a later one.
        repeat(25) { n ->
            assertEquals("run $n", 300, withTimeout(60_000) { engine.keyframes(short.path) }.size)
            assertEquals("run $n", 1, withTimeout(60_000) { engine.probe(short.path) }.streams.size)
        }
    }

    /** Picking a video while a job runs reads that video. The job then has to go on telling how far it is. */
    @Test
    fun aJobStillTellsHowFarItIsAfterAnotherVideoWasRead() = runBlocking {
        val short = File(dir, "short.mkv").path
        val times = mutableListOf<Double>()
        var read = 0.0
        withTimeout(60_000) {
            // -re takes as long as the video is: 8 seconds
            ProcessFfmpegEngine().execute(
                listOf("-hide_banner", "-re", "-f", "lavfi", "-i", "testsrc2=size=128x72:rate=24:duration=8", "-f", "null", "-")
            ).collect { event ->
                if (event !is EngineEvent.Progress) return@collect
                times += event.timeSeconds
                if (read == 0.0 && event.timeSeconds > 1) {
                    assertEquals(1, engine.probe(short).streams.size)
                    assertEquals(300, engine.keyframes(short).size)
                    engine.probeForEncoding(short)
                    read = event.timeSeconds
                }
            }
        }
        // Leaves out what was on its way while the video was read, and the last line of the job
        assertTrue("read at $read, then only $times", times.count { it > read + 2 && it < 7.5 } >= 3)
    }

    private fun ffmpeg(vararg arguments: String) {
        val session = FFmpegKit.executeWithArguments(arrayOf("-y", "-v", "error", *arguments))
        check(ReturnCode.isSuccess(session.returnCode)) { session.allLogsAsString.orEmpty() }
    }
}

package com.splitandmerge.mkvslice.smooth

import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.splitandmerge.mkvslice.domain.smooth.SmoothCodec
import com.splitandmerge.mkvslice.engine.impl.ProcessFfprobeEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.time.Duration.Companion.minutes

/** Re-encodes a short video with the encoder of the phone or emulator it runs on. */
@RunWith(AndroidJUnit4::class)
class SmoothTrialTest {

    @Test
    fun everyTrackIsKeptAndThereIsAKeyframeEverySecond() = runTest(timeout = 15.minutes) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val trial = SmoothTrial(context, ProcessFfprobeEngine(context)) { Log.i("SMOOTH", it) }
        trial.describePhone()
        val sample = trial.makeSample(width = 320, height = 180, rate = 30, seconds = 10, megabits = 1)

        val results = trial.run(sample.path, SmoothCodec.entries.filter(trial::has).map { SmoothTrial.Way(it) })

        assertTrue("no encoder at all", results.isNotEmpty())

        results.forEach {
            val name = it.way.label
            assertNull(name, it.error)
            assertEquals("$name: tracks", 4, it.packets.size)
            assertEquals("$name: pictures", 300, it.packets[0])
            assertEquals("$name: subtitles", 2, it.packets[3])
            assertTrue("$name: longest gap ${it.longestGap}", it.longestGap <= 1.1)
            assertTrue("$name: likeness ${it.likeness}", (it.likeness ?: 0.0) > 0.5)
        }
    }

    /** A 4K video that a Galaxy S25+ had made said 30000 pictures a second. Its keyframes stayed 20 seconds apart. */
    @Test
    fun aWrongFrameRateInTheFileStillGivesAKeyframeEverySecond() = runTest(timeout = 10.minutes) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val probe = ProcessFfprobeEngine(context)
        val trial = SmoothTrial(context, probe) { Log.i("SMOOTH", it) }
        val sample = trial.makeSample(width = 320, height = 180, rate = 24, seconds = 10, megabits = 1)
        val bytes = sample.readBytes()
        // The time of one picture, in nanoseconds: 1/24 of a second becomes 1/30000
        val place = bytes.indexOf(byteArrayOf(0x23, 0xE3.toByte(), 0x83.toByte(), 0x84.toByte()))
        assertTrue("the sample says no frame rate", place > 0)
        byteArrayOf(0, 0, 0x82.toByte(), 0x35).copyInto(bytes, place + 4)
        sample.writeBytes(bytes)
        val video = probe.probe(sample.path).streams.first()
        assertEquals(30_000.0, video.frameRate!!, 1.0)
        assertEquals(24.0, video.measuredFrameRate!!, 0.1)

        assertSmooth(trial.run(sample.path, listOf(SmoothTrial.Way(anEncoder(trial)))), pictures = 240, longestGap = 1.1)
    }

    /** As in a phone's own recordings: the pictures are not evenly spaced, and FFmpeg takes that for a very high rate. */
    @Test
    fun unevenPicturesStillGiveCloseKeyframes() = runTest(timeout = 10.minutes) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val probe = ProcessFfprobeEngine(context)
        val trial = SmoothTrial(context, probe) { Log.i("SMOOTH", it) }
        val uneven = File(context.getExternalFilesDir(null), "uneven.mkv")
        val source = File(context.getExternalFilesDir(null), "uneven.mp4")
        trial.ffmpeg(
            "-y", "-f", "lavfi", "-i", "testsrc2=size=320x180:rate=24:duration=10",
            "-vf", "settb=1/1000,setpts=(N/24+random(0)*0.02)/TB", "-fps_mode", "passthrough", "-enc_time_base", "1:1000",
            "-c:v", "mpeg4", "-b:v", "1M", "-g", "9999", "-bf", "0", uneven.path
        )
        trial.ffmpeg("-y", "-i", uneven.path, "-c", "copy", source.path)
        try {
            val video = probe.probe(source.path).streams.first()
            assertTrue("measured ${video.measuredFrameRate}", video.measuredFrameRate!! > 240)

            // The encoder is told no rate and takes it for 30, so 24 a second can be a little longer apart
            assertSmooth(trial.run(source.path, listOf(SmoothTrial.Way(anEncoder(trial)))), pictures = 240, longestGap = 1.4)
        } finally {
            uneven.delete()
            source.delete()
        }
    }

    private fun anEncoder(trial: SmoothTrial) = SmoothCodec.entries.first(trial::has)

    private fun assertSmooth(results: List<SmoothTrial.Outcome>, pictures: Int, longestGap: Double) {
        val result = results.single()
        assertNull(result.error)
        assertEquals("pictures", pictures, result.packets[0])
        assertTrue("longest gap ${result.longestGap}", result.longestGap <= longestGap)
    }

    private fun ByteArray.indexOf(pattern: ByteArray): Int =
        (0..size - pattern.size).firstOrNull { at -> pattern.indices.all { this[at + it] == pattern[it] } } ?: -1

    @Test
    fun theTestVideoIsInDownloadWithEveryTrack() = runTest(timeout = 5.minutes) {
        assumeTrue("Download needs Android 10", Build.VERSION.SDK_INT >= 29)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val probe = ProcessFfprobeEngine(context)
        val uri = SmoothTrial(context, probe) { Log.i("SMOOTH", it) }.makeTestVideo(seconds = 10, height = 180, megabits = 1)
        try {
            val path = context.contentResolver.query(uri, arrayOf(MediaStore.Downloads.RELATIVE_PATH), null, null, null)!!.use {
                it.moveToFirst()
                it.getString(0)
            }
            assertEquals("Download/${SmoothTrial.TEST_FOLDER}/", path)
            val video = probe.probe(uri.toString())
            assertEquals(listOf("video", "audio", "audio", "subtitle"), video.streams.map { it.codecType })
            assertEquals(10.0, video.format.durationSeconds, 0.5)
            // A split needs places to cut at
            assertTrue(probe.keyframes(uri.toString()).size >= 5)
        } finally {
            context.contentResolver.delete(uri, null, null)
        }
    }
}

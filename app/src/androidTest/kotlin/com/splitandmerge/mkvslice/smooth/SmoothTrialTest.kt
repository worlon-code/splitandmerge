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

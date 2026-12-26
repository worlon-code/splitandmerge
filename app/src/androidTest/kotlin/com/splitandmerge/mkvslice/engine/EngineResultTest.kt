package com.splitandmerge.mkvslice.engine

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.splitandmerge.mkvslice.engine.impl.ProcessFfmpegEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EngineResultTest {

    /** The app writes to its database on every step, so it can fall behind. */
    @Test
    fun theResultArrivesWhenTheAppIsBehind() = runBlocking {
        val events = mutableListOf<EngineEvent>()
        ProcessFfmpegEngine().execute(
            listOf(
                "-hide_banner", "-stats_period", "0.001",
                "-f", "lavfi", "-i", "testsrc2=size=320x180:rate=30:duration=60", "-f", "null", "-"
            )
        ).collect {
            events += it
            delay(50)
        }
        assertEquals(EngineEvent.Completed(0), events.last())
        assertTrue("only ${events.size} events, so nothing had to wait", events.size > 64)
    }
}

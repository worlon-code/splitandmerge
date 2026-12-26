package com.splitandmerge.mkvslice.engine

import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.splitandmerge.mkvslice.engine.impl.ProcessFfprobeEngine
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** A video behind a content address that is there first and gone later, as after a move or delete. */
@RunWith(AndroidJUnit4::class)
class MissingVideoTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val video = File(context.cacheDir, "logs/missing-video.mp4")

    @Before
    fun setUp() {
        video.parentFile!!.mkdirs()
        InstrumentationRegistry.getInstrumentation().context.assets.open("fixture_source_hevc.mp4").use { input ->
            video.outputStream().use { input.copyTo(it) }
        }
    }

    @After
    fun tearDown() {
        video.delete()
    }

    @Test
    fun itFailsAtOnceWhenTheVideoIsGone() = runBlocking {
        val engine = ProcessFfprobeEngine(context)
        val address = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", video).toString()
        assertEquals("video", engine.probe(address).streams.first().codecType)

        video.delete()
        // FFmpegKit's address number grows by one each time, so this goes past many open files
        repeat(40) {
            assertRefused { engine.probe(address) }
            assertRefused { engine.keyframes(address) }
        }
    }

    private suspend fun assertRefused(read: suspend () -> Unit) {
        try {
            withTimeout(10_000) { read() }
            fail("a video that is gone was read")
        } catch (e: EngineError.InputUnreadable) {
            assertEquals("not found", e.reason)
        }
    }
}

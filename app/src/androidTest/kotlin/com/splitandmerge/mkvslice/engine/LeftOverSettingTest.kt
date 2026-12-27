package com.splitandmerge.mkvslice.engine

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.antonkarpenko.ffmpegkit.FFmpegKit
import com.splitandmerge.mkvslice.domain.splitter.PartCheck
import com.splitandmerge.mkvslice.engine.impl.ProcessFfmpegEngine
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** A setting of one FFmpeg command must not change what the next one does. */
@RunWith(AndroidJUnit4::class)
class LeftOverSettingTest {

    private lateinit var dir: File
    private lateinit var source: File
    private val engine = ProcessFfmpegEngine()

    @Before
    fun setUp() {
        dir = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "left-over")
        dir.deleteRecursively()
        dir.mkdirs()
        source = File(dir, "source.wav").apply { writeBytes(silence(seconds = 4)) }
    }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun aPartIsWholeAfterACommandThatKeepsTimes() {
        // FFmpegKit has 10 threads. This many runs reach every one of them
        repeat(RUNS) { runEngine(listOf("-y", "-copyts", "-i", source.path, "-c", "copy", "-f", "matroska", "${dir.path}/k.mkv")) }

        // What the library does by itself, on one of its threads or another. When no part is empty any more, it was
        // mended and withoutLeftOvers can go
        val empty = (1..RUNS).any { i ->
            val byItself = File(dir, "by-itself$i.mkv")
            val done = CountDownLatch(1)
            FFmpegKit.executeWithArgumentsAsync(part(byItself).toTypedArray()) { done.countDown() }
            assertTrue(done.await(30, TimeUnit.SECONDS))
            !PartCheck.hasContent(byItself)
        }
        assertTrue("FFmpegKit now resets -copyts by itself", empty)

        repeat(RUNS) { i ->
            val file = File(dir, "part$i.mkv")
            runEngine(part(file))
            assertTrue("part of run $i is empty", PartCheck.hasContent(file))
        }
    }

    private fun part(output: File) = listOf(
        "-y", "-ss", "2", "-i", source.path, "-t", "2", "-c", "copy", "-avoid_negative_ts", "make_zero",
        "-f", "matroska", output.path
    )

    private fun runEngine(args: List<String>) = runBlocking {
        val exit = engine.execute(args).toList().filterIsInstance<EngineEvent.Completed>().single().exitCode
        assertEquals(0, exit)
    }

    private fun silence(seconds: Int): ByteArray {
        val rate = 8000
        val size = rate * 2 * seconds
        return ByteBuffer.allocate(44 + size).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + size); put("WAVEfmt ".toByteArray()); putInt(16)
            putShort(1); putShort(1); putInt(rate); putInt(rate * 2); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(size)
        }.array()
    }

    private companion object {
        const val RUNS = 12
    }
}

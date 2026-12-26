package com.splitandmerge.mkvslice.domain.smooth

import android.graphics.Color
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.smooth.SmoothTrial
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID
import javax.inject.Inject

/** The whole job, with the encoder of the phone or emulator it runs on. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class SmoothEncoderTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject lateinit var smoothEncoder: SmoothEncoder
    @Inject lateinit var jobDao: JobDao
    @Inject lateinit var probeEngine: FfprobeEngine

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val outDir = File(context.cacheDir, "smooth-test-out")

    @Before
    fun setUp() {
        hiltRule.inject()
        outDir.deleteRecursively()
        outDir.mkdirs()
    }

    @After
    fun tearDown() {
        outDir.deleteRecursively()
    }

    private suspend fun sample(seconds: Int) =
        SmoothTrial(context, probeEngine) {}.makeSample(width = 320, height = 180, rate = 30, seconds = seconds, megabits = 1)

    private suspend fun addJob(source: File, size: SmoothSize = SmoothSize.SAME): String {
        val id = UUID.randomUUID().toString()
        jobDao.upsert(
            JobEntity(
                id = id, type = JobType.SMOOTH, createdAt = 1, updatedAt = 1, status = JobStatus.QUEUED, progressPct = 0,
                sourceUri = Uri.fromFile(source).toString(), outputDirUri = Uri.fromFile(outDir).toString(),
                outputBaseName = "Film (smooth)", outputContainer = ".mkv", smoothSize = size.name
            )
        )
        return id
    }

    private fun leftOvers() = context.cacheDir.list()!!.filter { it.startsWith("smooth_") }

    @Test
    fun theNewVideoHasEveryTrackAndAJumpPointEverySecond() = runBlocking {
        val source = sample(seconds = 25)
        val bytes = source.readBytes()
        val before = probeEngine.probe(source.path)
        assertEquals(20.0, longestGapOf(probeEngine, source.path, before), 0.1)
        val id = addJob(source)

        smoothEncoder.run(id)

        val job = jobDao.getById(id)!!
        assertEquals("${job.errorMessage}", JobStatus.DONE, job.status)
        val made = File(outDir, "Film (smooth).mkv")
        assertEquals(Uri.fromFile(made).toString(), job.outputUri)
        val after = probeEngine.probe(made.path)
        assertEquals(before.streams.map { it.codecType to it.language }, after.streams.map { it.codecType to it.language })
        // Only the picture is new
        assertEquals(before.streams.drop(1).map { it.codecName }, after.streams.drop(1).map { it.codecName })
        assertEquals(before.format.durationSeconds, after.format.durationSeconds, 0.2)
        val gap = longestGapOf(probeEngine, made.path, after)
        assertTrue("longest gap $gap", gap <= 1.1)
        assertTrue("the original was changed", bytes.contentEquals(source.readBytes()))
        assertEquals(emptyList<String>(), leftOvers())

        // A second time, the first one stays
        val again = addJob(source, SmoothSize.SMALLER)
        smoothEncoder.run(again)
        assertEquals("${jobDao.getById(again)!!.errorMessage}", JobStatus.DONE, jobDao.getById(again)!!.status)
        assertEquals(2, outDir.list()!!.size)
        source.delete()
        Unit
    }

    /** A phone stores such a video lying down, with a note to turn it. */
    @Test
    fun aVideoOfAPhoneHeldUprightStaysUpright() = runBlocking {
        val source = asset("fixture_upright.mp4")
        assertEquals("rotation", 90, probeEngine.probeForEncoding(source.path).streams.first().rotation)
        val id = addJob(source)
        smoothEncoder.run(id)
        assertEquals("${jobDao.getById(id)!!.errorMessage}", JobStatus.DONE, jobDao.getById(id)!!.status)

        assertEquals("180x320, red on the left, blue on the right", look(source))
        assertEquals(look(source), look(File(outDir, "Film (smooth).mkv")))
        source.delete()
        Unit
    }

    /** The app's FFmpeg can't decode AV1 by itself, so the phone's own decoder has to. */
    @Test
    fun anAv1VideoIsReadWithThePhonesDecoder() = runBlocking {
        // Red on the left, blue on the right, 22 seconds with a keyframe every 10
        val source = asset("fixture_av1.mp4")
        assertEquals("av1", probeEngine.probe(source.path).streams.first().codecName)
        val id = addJob(source)

        smoothEncoder.run(id)

        // Not every device has one: the emulator with Android 11 has none. The app has to say so then
        if (!hasAv1Decoder()) {
            val message = jobDao.getById(id)!!.errorMessage.orEmpty()
            assertTrue(message, "this phone can't read that" in message)
            assertEquals(emptyList<String>(), outDir.list()!!.toList())
            source.delete()
            return@runBlocking
        }
        assertEquals("${jobDao.getById(id)!!.errorMessage}", JobStatus.DONE, jobDao.getById(id)!!.status)
        val made = File(outDir, "Film (smooth).mkv")
        val after = probeEngine.probe(made.path)
        assertTrue("still ${after.streams.first().codecName}", after.streams.first().codecName in setOf("h264", "hevc"))
        assertEquals(660, pictures(made))
        assertEquals("320x180, red on the left, blue on the right", look(made))
        val gap = longestGapOf(probeEngine, made.path, after)
        assertTrue("longest gap $gap", gap <= 1.1)
        source.delete()
        Unit
    }

    private fun hasAv1Decoder() = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        .any { !it.isEncoder && "video/av01" in it.supportedTypes }

    private fun asset(name: String) = File(context.cacheDir, name).apply {
        InstrumentationRegistry.getInstrumentation().context.assets.open(name).use { input ->
            outputStream().use { input.copyTo(it) }
        }
    }

    /** How many pictures the video track has. */
    private fun pictures(file: File): Int = MediaExtractor().run {
        setDataSource(file.path)
        selectTrack((0 until trackCount).first { getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/") })
        var count = 0
        while (sampleTime >= 0) {
            count++
            advance()
        }
        release()
        count
    }

    /** The size and the colours of a picture as Android shows it. */
    private fun look(file: File): String = MediaMetadataRetriever().run {
        setDataSource(file.path)
        val picture = getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST)!!
        release()
        fun colour(x: Int) = picture.getPixel(x, picture.height / 2).let { if (Color.red(it) > Color.blue(it)) "red" else "blue" }
        "${picture.width}x${picture.height}, ${colour(picture.width / 10)} on the left, ${colour(picture.width * 9 / 10)} on the right"
    }

    @Test
    fun aCancelledJobLeavesNothingBehind() = runBlocking {
        val source = sample(seconds = 60)
        val id = addJob(source)
        val work = launch(Dispatchers.IO) { smoothEncoder.run(id) }
        while (work.isActive && (jobDao.getById(id)?.progressPct ?: 0) == 0) delay(50)
        assertTrue("it was finished before it could be cancelled", work.isActive)
        work.cancelAndJoin()

        assertEquals(emptyList<String>(), outDir.list()!!.toList())
        assertEquals(emptyList<String>(), leftOvers())
        assertTrue(source.exists())
        source.delete()
        Unit
    }

    @Test
    fun aFileThatCannotBeDoneSaysWhy() = runBlocking {
        val source = File(outDir, "words.mkv").apply { writeText("This is not a video") }
        val id = addJob(source)
        smoothEncoder.run(id)
        val job = jobDao.getById(id)!!
        assertEquals(JobStatus.FAILED, job.status)
        assertTrue("${job.errorMessage}", !job.errorMessage.isNullOrBlank())
        assertNull(job.outputUri)
        assertEquals(listOf("words.mkv"), outDir.list()!!.toList())
    }
}

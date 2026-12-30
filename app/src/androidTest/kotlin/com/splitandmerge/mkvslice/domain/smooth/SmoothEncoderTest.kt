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

    /** Also on a device without an AV1 decoder, such as the emulator with Android 11. */
    @Test
    fun anAv1VideoIsRead() = runBlocking {
        // Red on the left, blue on the right, 22 seconds with a keyframe every 10
        val source = asset("fixture_av1.mp4")
        assertEquals("av1", probeEngine.probe(source.path).streams.first().codecName)
        val id = addJob(source)
        // A phone's own chip has a test of its own below
        smoothEncoder.chipEncoder.decoderFor = { _, _ -> null }

        smoothEncoder.run(id)

        assertEquals("${jobDao.getById(id)!!.errorMessage}", JobStatus.DONE, jobDao.getById(id)!!.status)
        val made = File(outDir, "Film (smooth).mkv")
        val after = probeEngine.probe(made.path)
        assertTrue("still ${after.streams.first().codecName}", after.streams.first().codecName in setOf("h264", "hevc"))
        val details = SmoothDetails.rows(jobDao.getById(id)!!.jobDetails).toMap()
        assertEquals("$details", listOf("Video", "Read with", "Why", "Written with", "Time taken"), details.keys.toList())
        assertEquals(660, pictures(made))
        assertEquals("320x180, red on the left, blue on the right", look(made))
        val gap = longestGapOf(probeEngine, made.path, after)
        assertTrue("longest gap $gap", gap <= 1.1)
        source.delete()
        Unit
    }

    /** An emulator has no chip, so Android's own programs stand in for it. The way through is the same. */
    private fun decoderOfAnyKind(mimeType: String): String? = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        .firstOrNull { !it.isEncoder && mimeType in it.supportedTypes }?.name

    @Test
    fun theChipAloneKeepsEveryPictureAndItsTime() = runBlocking {
        val av1 = asset("fixture_av1.mp4")
        val trial = SmoothTrial(context, probeEngine) {}
        suspend fun make(vararg arguments: String) {
            val session = trial.ffmpeg(*arguments)
            assertEquals(session.allLogsAsString.takeLast(1500), 0, session.returnCode?.value)
        }
        // An older emulator has nothing for AV1
        val h264 = File(context.cacheDir, "film.ts")
        make(
            "-y", "-c:v", "libdav1d", "-i", av1.path, "-map", "0:v", "-c:v", "h264_mediacodec", "-b:v", "1M", "-g", "250",
            "-bf", "0", "-pix_fmt", "nv12", h264.path
        )
        val films = listOf(h264) + listOfNotNull(av1.takeIf { decoderOfAnyKind("video/av01") != null })
        // The picture starts after the sound in one of them, and the whole file starts late in the other
        for ((film, name, options) in films.flatMap {
            listOf(
                Triple(it, "late_picture_${it.extension}.mp4", listOf("-itsoffset", "0.5")),
                Triple(it, "late_file_${it.extension}.mkv", listOf("-itsoffset", "0.7"))
            )
        }) {
            val source = File(context.cacheDir, name)
            val sound = if (name.endsWith(".mkv")) listOf("-itsoffset", "0.7") else emptyList()
            make(
                *(listOf("-y") + options + listOf("-i", film.path) + sound +
                    listOf("-f", "lavfi", "-i", "sine=duration=22", "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-c:a", "aac", source.path))
                    .toTypedArray()
            )
            // Through FFmpeg first: a copy to MKV can move all tracks by the 23 ms that AAC starts early
            smoothEncoder.chipEncoder.decoderFor = { _, _ -> null }
            val other = jobDao.getById(addJob(source).also { smoothEncoder.run(it) })!!
            assertEquals("$name: ${other.errorMessage}", JobStatus.DONE, other.status)
            val expected = File(Uri.parse(other.outputUri).path!!).let { file -> probeEngine.probe(file.path).also { file.delete() } }

            smoothEncoder.chipEncoder.decoderFor = { mimeType, _ -> decoderOfAnyKind(mimeType) }
            val job = jobDao.getById(addJob(source).also { smoothEncoder.run(it) })!!
            assertEquals("$name: ${job.errorMessage}", JobStatus.DONE, job.status)
            val details = SmoothDetails.rows(job.jobDetails).toMap()
            assertEquals("$name: $details", "The phone's video chip, straight to its encoder", details["Read with"])
            val made = File(Uri.parse(job.outputUri).path!!)
            val after = probeEngine.probe(made.path)
            assertEquals(name, 660, pictures(made))
            assertEquals(name, expected.streams.map { it.codecType }, after.streams.map { it.codecType })
            for ((one, two) in expected.streams zip after.streams) {
                assertEquals("$name: start of the ${one.codecType}", one.startTime!!, two.startTime!!, 0.0015)
            }
            assertEquals("$name: length", expected.format.durationSeconds, after.format.durationSeconds, 0.04)
            assertEquals(name, "320x180, red on the left, blue on the right", look(made))
            val gap = longestGapOf(probeEngine, made.path, after)
            assertTrue("$name: longest gap $gap", gap <= 1.1)
            assertEquals(emptyList<String>(), leftOvers())
            source.delete()
            made.delete()
        }
        films.forEach { it.delete() }
        Unit
    }

    @Test
    fun whenTheChipFailsTheOtherWayFinishesTheJob() = runBlocking {
        val source = asset("fixture_av1.mp4")
        smoothEncoder.chipEncoder.decoderFor = { _, _ -> "no.such.decoder" }
        val id = addJob(source)

        smoothEncoder.run(id)

        val job = jobDao.getById(id)!!
        assertEquals("${job.errorMessage}", JobStatus.DONE, job.status)
        assertTrue("${job.jobDetails}", "video chip" !in job.jobDetails!!)
        assertEquals(660, pictures(File(outDir, "Film (smooth).mkv")))
        source.delete()
        Unit
    }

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

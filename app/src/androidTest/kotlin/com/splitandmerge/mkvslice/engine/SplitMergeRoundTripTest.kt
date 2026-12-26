package com.splitandmerge.mkvslice.engine

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.antonkarpenko.ffmpegkit.FFmpegKit
import com.antonkarpenko.ffmpegkit.FFprobeKit
import com.antonkarpenko.ffmpegkit.ReturnCode
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.domain.merger.Merger
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.PartStatus
import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.domain.splitter.Splitter
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.sin

/** Splits a video that has a bit of everything, merges the parts and compares the two. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class SplitMergeRoundTripTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject lateinit var jobDao: JobDao
    @Inject lateinit var splitter: Splitter
    @Inject lateinit var merger: Merger
    @Inject lateinit var ffprobeEngine: FfprobeEngine
    @Inject lateinit var settingsRepository: SettingsRepository

    private lateinit var workingDir: File

    @Before
    fun setUp() {
        hiltRule.inject()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        workingDir = File(context.cacheDir, "round-trip").apply { deleteRecursively(); mkdirs() }
    }

    @After
    fun tearDown() {
        runBlocking { settingsRepository.setImproveReliability(true) }
        workingDir.deleteRecursively()
    }

    @Test
    fun nothingIsLostWhenPartsAreCopiedFirst() = runTest(timeout = TIMEOUT) {
        settingsRepository.setImproveReliability(true)
        checkRoundTrip(createRichMkv())
    }

    @Test
    fun nothingIsLostWhenPartsAreReadInPlace() = runTest(timeout = TIMEOUT) {
        settingsRepository.setImproveReliability(false)
        checkRoundTrip(createRichMkv())
    }

    @Test
    fun mp4SubtitlesBecomeTextAndTheRestIsUntouched() = runTest(timeout = TIMEOUT) {
        val source = File(workingDir, "film.mp4")
        ffmpeg(
            "-y", "-i", asset("fixture_source_hevc.mp4").path, "-i", tone(440).path, "-i", srt().path,
            "-map", "0:v", "-map", "1:a", "-map", "2:s",
            "-c:v", "copy", "-c:a", "aac", "-c:s", "mov_text", source.path
        )
        val merged = splitAndMerge(source)

        val tracks = ffprobeEngine.probe(merged.path).streams
        assertEquals(listOf("hevc", "aac", "subrip"), tracks.map { it.codecName })
        // MP4 fills the time between two texts with empty ones, which an MKV file doesn't need
        assertPacketsKept(source, merged, tracks = 2)
        assertEquals("subtitle texts", 2, packetCounts(merged)[2])
    }

    @Test
    fun anHdr10VideoKeepsItsColours() = runTest(timeout = TIMEOUT) {
        checkPicture("fixture_hdr10.mkv", "yuv420p10le", "bt2020", "smpte2084", "bt2020nc", "MaxCLL=1000", "max_luminance=1000.0")
    }

    @Test
    fun aDolbyVisionVideoIsStillOne() = runTest(timeout = TIMEOUT) {
        checkPicture("fixture_dolby_vision.mp4", "yuv420p10le", "smpte2084", "DOVI configuration record: version: 1.0, profile: 8", "MaxCLL=1000")
    }

    @Test
    fun a3dVideoIsStillShownIn3d() = runTest(timeout = TIMEOUT) {
        checkPicture("fixture_3d.mkv", "stereo3d: side by side")
    }

    @Test
    fun aVideoOfAPhoneHeldUprightIsStillUpright() = runTest(timeout = TIMEOUT) {
        checkPicture("fixture_upright.mp4", "displaymatrix: rotation of 90")
    }

    /** A split leaves out pictures by their time, which FFmpeg gives as a number and a unit. */
    @Test
    fun theTimeOfAPictureIsInSecondsInAnyKindOfFile() = runTest(timeout = TIMEOUT) {
        val report = listOf("fixture_upright.mp4", "fixture_dolby_vision.mp4", "fixture_3d.mkv").map { name ->
            val source = asset(name)
            fun kept(drop: String): Int {
                val out = File(workingDir, "kept.mkv")
                ffmpeg("-y", "-i", source.path, "-map", "0:v", "-c", "copy", "-bsf:v", "noise=drop=$drop", "-f", "matroska", out.path)
                return packetCounts(out).firstOrNull() ?: 0
            }
            val units = listOf(1, 24, 48, 90, 600, 1000, 12288, 24000, 90000, 1000000)
            Triple(
                name, kept("gte(pts*tb\\,2.99)"),
                "unit: " + units.map { it to kept("gt(tb*$it\\,0.999)*lt(tb*$it\\,1.001)") }.filter { it.second == 0 }.map { it.first } +
                    ", numbers: " + units.map { it to kept("gte(pts\\,2.99*$it)") }.filter { it.second == 72 }.map { it.first }
            )
        }
        assertTrue("$report", report.all { it.second == 72 })
    }

    @Test
    fun tracksThatWereLeftOutAreNotInTheParts() = runTest(timeout = TIMEOUT) {
        val source = createRichMkv()
        val merged = splitAndMerge(source, leftOutTracks = "1,4")

        fun describe(probe: ProbeResult) = probe.streams.map { listOf(it.codecType, it.codecName, it.language, it.title) }
        val before = describe(ffprobeEngine.probe(source.path))
        assertEquals(before.filterIndexed { i, _ -> i != 1 && i != 4 }, describe(ffprobeEngine.probe(merged.path)))
        val counts = packetCounts(source).filterIndexed { i, _ -> i != 1 && i != 4 }
        assertEquals("sound, subtitles and cover", counts.drop(1), packetCounts(merged).drop(1))
    }

    @Test
    fun anInterruptedSplitMakesOnlyTheMissingPart() = runTest(timeout = TIMEOUT) {
        val source = createRichMkv()
        val split = job(JobType.SPLIT, "split").copy(
            sourceUri = source.path, mode = SplitMode.EXACT_PARTS, requestedParts = PARTS
        )
        jobDao.upsert(split)
        splitter.runSplit(split.id)
        assertDone(split.id)

        // As if the phone had switched off while the last part was being written
        val made = jobDao.getPartsForJob(split.id)
        val files = made.map { File(Uri.parse(it.sourceUri).path!!) }
        val whole = files.last().length()
        files.last().writeBytes(ByteArray(1000))
        files.dropLast(1).forEach { it.setLastModified(1_000_000_000_000L) }
        jobDao.upsertPart(made.last().copy(status = PartStatus.FAILED, sourceUri = null, sizeBytes = null))
        jobDao.upsert(jobDao.getById(split.id)!!.copy(status = JobStatus.FAILED))
        val folder = files.first().parentFile!!
        val names = folder.list()!!.sorted()

        jobDao.requeueJob(split.id, now = System.currentTimeMillis(), resume = true)
        splitter.runSplit(split.id)

        assertDone(split.id)
        assertEquals("the same files, and no second folder", names, folder.list()!!.sorted())
        assertEquals(listOf("split"), workingDir.list()!!.filter { it.startsWith("split") })
        assertEquals(listOf(1, 2, 3), jobDao.getPartsForJob(split.id).map { it.index })
        files.dropLast(1).forEach { assertEquals("${it.name} is left alone", 1_000_000_000_000L, it.lastModified()) }
        assertEquals("size of the last part", whole.toDouble(), files.last().length().toDouble(), 100.0)
    }

    private suspend fun checkRoundTrip(source: File) {
        val merged = splitAndMerge(source)
        val before = ffprobeEngine.probe(source.path)
        val after = ffprobeEngine.probe(merged.path)

        fun describe(probe: ProbeResult) = probe.streams.map {
            listOf(
                it.codecType, it.codecName, it.language, it.title, it.disposition["default"],
                it.disposition["forced"], it.isCover, it.attachmentName, it.attachmentMimeType
            )
        }
        assertEquals("tracks", describe(before).joinToString("\n"), describe(after).joinToString("\n"))
        assertEquals("title", "Round trip", after.format.tags.entries.first { it.key.equals("title", true) }.value)

        assertEquals("chapter titles", before.chapters.map { it.title }, after.chapters.map { it.title })
        before.chapters.zip(after.chapters).forEach { (a, b) ->
            assertEquals("start of ${a.title}", a.startSeconds, b.startSeconds, 0.02)
            assertEquals("end of ${a.title}", a.endSeconds, b.endSeconds, 0.02)
        }
        assertEquals("length", before.format.durationSeconds, after.format.durationSeconds, 0.05)
        assertPacketsKept(source, merged)
    }

    /** The parts and the merged video are marked as the source is, and hold the very same pictures. */
    private suspend fun checkPicture(name: String, vararg marks: String) {
        val source = asset(name)
        val before = pictureMarks(source)
        marks.forEach { mark -> assertTrue("$mark is in the source: $before", before.any { mark in it }) }

        val merged = splitAndMerge(source)
        val parts = workingDir.walk().filter { it.name != merged.name && it.path != source.path && it.extension == "mkv" }.toList()
        assertEquals("parts", PARTS, parts.size)
        (parts + merged).forEach { assertEquals(it.name, before.joinToString("\n"), pictureMarks(it).joinToString("\n")) }

        // The keyframe at a cut can be there twice
        val shown = shownPictures(source)
        val order = shownPictures(merged).map { shown.indexOf(it) }
        assertEquals("shown pictures, all in all $order", shown.indices.toList(), order.distinct())
        assertPacketsKept(source, merged)
        // FFmpeg repeats the settings of H.264 at each keyframe when it joins files, so only HEVC is stored the same
        if ("codec_name=hevc" in before) assertEquals("stored pictures", storedPictures(source), storedPictures(merged).distinct())
    }

    /** What the file says of its picture: the format, the colours and the extra data. */
    private fun pictureMarks(file: File): List<String> {
        val format = ffprobe(
            "-v", "error", "-select_streams", "v", "-show_entries",
            "stream=codec_name,profile,pix_fmt,width,height,color_range,color_space,color_transfer,color_primaries",
            "-of", "default=noprint_wrappers=1", file.path
        )
        // The app's FFprobe leaves the extra data out of what it lists, and only has it in its messages
        val extra = ffprobe("-hide_banner", file.path)
            .dropWhile { !it.startsWith("Side data:") }.drop(1).takeWhile { !it.startsWith("Stream #") }
        return format.sorted() + extra.sorted()
    }

    private fun videoTimes(file: File) =
        ffprobe("-v", "error", "-select_streams", "v", "-show_entries", "packet=pts_time,flags", "-of", "csv=p=0", file.path)

    /** A checksum of each stored picture, with everything that is stored with it. */
    private fun storedPictures(file: File): List<String> = ffprobe(
        "-v", "error", "-select_streams", "v", "-show_entries", "packet=data_hash", "-show_data_hash", "MD5",
        "-of", "csv=p=0", file.path
    )

    /** A checksum of each picture as a player shows it. */
    private fun shownPictures(file: File): List<String> {
        val list = File(workingDir, "pictures.txt")
        ffmpeg("-y", "-i", file.path, "-map", "0:v", "-fps_mode", "passthrough", "-f", "framemd5", list.path)
        return list.readLines().filter { !it.startsWith("#") }.map { it.substringAfterLast(",").trim() }
    }

    private fun ffprobe(vararg arguments: String): List<String> =
        FFprobeKit.executeWithArguments(arguments).output.trim().lines().map { it.trim().trimEnd(',') }.filter { it.isNotEmpty() }

    /**
     * Every packet has to be there. The keyframe at each cut can be in both parts, and is then in the
     * video twice; that depends on the order the source stores its pictures in.
     */
    private fun assertPacketsKept(source: File, merged: File, tracks: Int = Int.MAX_VALUE) {
        val before = packetCounts(source).take(tracks)
        val after = packetCounts(merged).take(tracks)
        assertEquals("number of tracks", before.size, after.size)
        assertTrue(
            "video packets: ${after[0]}, and ${before[0]} in the source. Times: ${videoTimes(merged)}",
            after[0] in before[0]..before[0] + PARTS - 1
        )
        assertEquals("packets of the other tracks", before.drop(1), after.drop(1))
    }

    private suspend fun splitAndMerge(source: File, leftOutTracks: String? = null): File {
        val split = job(JobType.SPLIT, "split").copy(
            sourceUri = source.path, mode = SplitMode.EXACT_PARTS, requestedParts = PARTS, leftOutTracks = leftOutTracks
        )
        jobDao.upsert(split)
        splitter.runSplit(split.id)
        assertDone(split.id)

        // The addresses that were saved with the job, as "Merge these parts back" uses them
        val parts = jobDao.getPartsForJob(split.id)
        assertEquals(PARTS, parts.size)

        val merge = job(JobType.MERGE, "merged")
        jobDao.insertJobWithFiles(merge, parts.map {
            PartEntity(
                id = UUID.randomUUID().toString(), jobId = merge.id, index = it.index, name = it.name,
                sourceUri = it.sourceUri, startSec = 0.0, endSec = 0.0, status = PartStatus.PENDING
            )
        })
        merger.runMerge(merge.id)
        assertDone(merge.id)

        val left = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir.list().orEmpty()
            .filter { it.startsWith("staged_") || it.startsWith("merge_tmp") || it.startsWith("attached_") || it.endsWith(".tmp") }
        assertTrue("temporary files left: $left", left.isEmpty())

        return File(Uri.parse(jobDao.getById(merge.id)!!.outputUri).path!!)
    }

    private suspend fun assertDone(jobId: String) {
        val job = jobDao.getById(jobId)
        assertEquals("job failed: ${job?.errorMessage}", JobStatus.DONE, job?.status)
    }

    private fun job(type: JobType, name: String) = JobEntity(
        id = UUID.randomUUID().toString(),
        type = type,
        createdAt = System.currentTimeMillis(),
        updatedAt = System.currentTimeMillis(),
        status = JobStatus.QUEUED,
        progressPct = 0,
        sourceUri = "",
        outputDirUri = Uri.fromFile(workingDir).toString(),
        outputBaseName = name,
        outputContainer = ".mkv"
    )

    private fun createRichMkv(): File {
        val chapters = File(workingDir, "chapters.txt").apply {
            writeText(
                ";FFMETADATA1\ntitle=Round trip\n" +
                    listOf(Triple(0, 2500, "One"), Triple(2500, 7000, "Two"), Triple(7000, 9900, "Three"))
                        .joinToString("") { (start, end, title) ->
                            "[CHAPTER]\nTIMEBASE=1/1000\nSTART=$start\nEND=$end\ntitle=$title\n"
                        }
            )
        }
        val font = File(workingDir, "film.ttf").apply { writeBytes(ByteArray(5000) { it.toByte() }) }
        val cover = File(workingDir, "cover.jpg").apply {
            val picture = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
            outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        val source = File(workingDir, "film.mkv")
        ffmpeg(
            "-y",
            "-i", asset("fixture_source_hevc.mp4").path,
            "-i", tone(440).path, "-i", tone(880).path,
            "-i", srt().path, "-i", asset("fixture_subtitle.ass").path,
            "-f", "ffmetadata", "-i", chapters.path,
            "-map", "0:v", "-map", "1:a", "-map", "2:a", "-map", "3:s", "-map", "4:s",
            "-map_metadata", "5", "-map_chapters", "5",
            "-c:v", "copy", "-c:a:0", "ac3", "-c:a:1", "aac", "-c:s:0", "subrip", "-c:s:1", "ass",
            "-metadata:s:a:0", "language=tel", "-metadata:s:a:0", "title=Telugu",
            "-metadata:s:a:1", "language=eng",
            "-metadata:s:s:0", "language=eng",
            "-metadata:s:s:1", "language=hin", "-metadata:s:s:1", "title=Signs",
            "-disposition:a:0", "default", "-disposition:a:1", "0",
            "-disposition:s:0", "0", "-disposition:s:1", "default+forced",
            "-attach", font.path, "-attach", cover.path,
            "-metadata:s:t:0", "mimetype=font/ttf", "-metadata:s:t:0", "filename=film.ttf",
            "-metadata:s:t:1", "mimetype=image/jpeg", "-metadata:s:t:1", "filename=cover.jpg",
            source.path
        )
        return source
    }

    /** Ten seconds of a tone, as a WAV file. */
    private fun tone(hertz: Int): File {
        val rate = 48_000
        val samples = rate * 10
        val data = ByteBuffer.allocate(44 + samples * 2).order(ByteOrder.LITTLE_ENDIAN)
        data.put("RIFF".toByteArray()).putInt(36 + samples * 2).put("WAVEfmt ".toByteArray())
        data.putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        data.put("data".toByteArray()).putInt(samples * 2)
        repeat(samples) { data.putShort((8000 * sin(2 * PI * hertz * it / rate)).toInt().toShort()) }
        return File(workingDir, "tone$hertz.wav").apply { writeBytes(data.array()) }
    }

    private fun srt() = File(workingDir, "words.srt").apply {
        writeText("1\n00:00:01,000 --> 00:00:02,000\nHello\n\n2\n00:00:07,000 --> 00:00:09,000\nAnd goodbye\n")
    }

    private fun asset(name: String): File = File(workingDir, name).apply {
        InstrumentationRegistry.getInstrumentation().context.assets.open(name).use { input ->
            outputStream().use { input.copyTo(it) }
        }
    }

    private fun ffmpeg(vararg arguments: String) {
        val session = FFmpegKit.executeWithArguments(arguments)
        assertTrue("making the video failed: ${session.allLogsAsString}", ReturnCode.isSuccess(session.returnCode))
    }

    private fun packetCounts(file: File): List<Int> {
        val session = FFprobeKit.executeWithArguments(
            arrayOf(
                "-v", "error", "-count_packets", "-show_entries", "stream=codec_type,nb_read_packets",
                "-of", "csv=p=0", file.path
            )
        )
        // Attached files have no packets
        return session.output.trim().lines().map { it.split(",") }
            .filter { it[0] in listOf("video", "audio", "subtitle") }
            .map { it[1].toInt() }
    }

    private companion object {
        const val PARTS = 3
        val TIMEOUT = kotlin.time.Duration.parse("10m")
    }
}

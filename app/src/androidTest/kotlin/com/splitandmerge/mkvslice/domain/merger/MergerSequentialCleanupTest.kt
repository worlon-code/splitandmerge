package com.splitandmerge.mkvslice.domain.merger

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.antonkarpenko.ffmpegkit.FFmpegKit
import com.antonkarpenko.ffmpegkit.ReturnCode
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.PartStatus
import com.splitandmerge.mkvslice.engine.FfmpegEngine
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest

import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.platform.io.FileSystem

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class MergerSequentialCleanupTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject lateinit var jobDao: JobDao
    @Inject lateinit var ffmpegEngine: FfmpegEngine
    @Inject lateinit var ffprobeEngine: FfprobeEngine
    @Inject lateinit var mergeValidator: MergeValidator
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var fileSystem: FileSystem
    @Inject lateinit var partModeDetector: PartModeDetector
    @Inject lateinit var transportMerger: TransportMerger

    private lateinit var workingDir: File
    private lateinit var part1: File
    private lateinit var part2: File

    @Before
    fun setUp() {
        hiltRule.inject()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        workingDir = File(context.cacheDir, "cleanup-test").apply { deleteRecursively(); mkdirs() }
        val source = File(workingDir, "source.mp4")
        InstrumentationRegistry.getInstrumentation().context.assets.open("fixture_source_hevc.mp4").use { input ->
            source.outputStream().use { input.copyTo(it) }
        }
        part1 = File(workingDir, "part1.mkv")
        part2 = File(workingDir, "part2.mkv")
        listOf(part1, part2).forEach { part ->
            val session = FFmpegKit.executeWithArguments(arrayOf("-y", "-i", source.path, "-c", "copy", part.path))
            assertTrue("making a part failed", ReturnCode.isSuccess(session.returnCode))
        }
    }

    @After
    fun tearDown() {
        workingDir.deleteRecursively()
    }

    @Test
    fun copiedPartsAreGoneBeforeTheMergedFileIsCopied() = runTest(timeout = kotlin.time.Duration.parse("10m")) {
        settingsRepository.setImproveReliability(true)
        val staged = mutableListOf<File>()
        var leftAtCopyOut: List<String>? = null
        val recording = object : FileSystem by fileSystem {
            override fun openOutput(file: File) = fileSystem.openOutput(file).also { staged += file }

            override fun openInput(file: File): InputStream {
                if (file.name == "merge_tmp.mkv") leftAtCopyOut = staged.filter { it.exists() }.map { it.name }
                return fileSystem.openInput(file)
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val merger = Merger(
            context, jobDao, ffmpegEngine, ffprobeEngine, mergeValidator, settingsRepository, recording,
            partModeDetector, transportMerger
        )

        val jobId = UUID.randomUUID().toString()
        jobDao.insertJobWithFiles(
            JobEntity(
                id = jobId,
                type = JobType.MERGE,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                status = JobStatus.QUEUED,
                progressPct = 0,
                sourceUri = "",
                outputDirUri = Uri.fromFile(workingDir).toString(),
                outputBaseName = "cleanup_merged",
                outputContainer = ".mkv"
            ),
            listOf(part1, part2).mapIndexed { i, part ->
                PartEntity(
                    id = UUID.randomUUID().toString(),
                    jobId = jobId,
                    index = i + 1,
                    name = part.name,
                    sourceUri = Uri.fromFile(part).toString(),
                    startSec = 0.0,
                    endSec = 0.0,
                    status = PartStatus.PENDING
                )
            }
        )

        merger.runMerge(jobId)

        val job = jobDao.getById(jobId)
        assertEquals("merge failed: ${job?.errorMessage}", JobStatus.DONE, job?.status)
        assertEquals("both parts are copied first", 2, staged.size)
        assertEquals("parts still there when the merged file is copied", emptyList<String>(), leftAtCopyOut)
        assertTrue("the user's own parts must stay", part1.exists() && part2.exists())
    }
}

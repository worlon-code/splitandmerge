package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.engine.EngineEvent
import com.splitandmerge.mkvslice.engine.FfmpegEngine
import com.splitandmerge.mkvslice.engine.FormatInfo
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class DecoderTrialTest {

    private val video = StreamInfo(0, "video", "av1", width = 1920, height = 1080, frameRate = 30.0)
    private val way = SmoothWay(SmoothCodec.HEVC, 4_000_000)

    private val remembered = mutableMapOf<String, String>()
    private val settings = object : SettingsRepository by mockk(relaxed = true) {
        override suspend fun getAv1Decoder(kind: String) = remembered[kind]
        override suspend fun setAv1Decoder(kind: String, decoder: String) { remembered[kind] = decoder }
    }

    private val commands = mutableListOf<List<String>>()

    /** How long each decoder takes, and which ones fail. */
    private var seconds = mapOf(Av1Decoder.DAV1D to 5L, Av1Decoder.CHIP to 4L)
    private var failing = emptySet<String>()
    private var now = 0L
    private var trials = 0

    private val engine = mockk<FfmpegEngine> {
        every { execute(any()) } answers {
            val command = firstArg<List<String>>()
            commands += command
            val decoder = command[command.indexOf("-c:0") + 1]
            now += seconds.getValue(decoder) * 1_000_000_000
            flowOf(EngineEvent.Completed(if (decoder in failing) 1 else 0))
        }
    }

    private val trial = DecoderTrial(engine, settings).apply {
        chipName = { "c2.test.av1.decoder" }
        clock = { now }
    }

    private fun probe(video: StreamInfo = this.video, length: Double = 600.0) =
        ProbeResult(streams = listOf(video), format = FormatInfo("in.mp4", 1, "mp4", durationSeconds = length, sizeBytes = 1, bitRate = 1))

    private suspend fun choose(probe: ProbeResult = probe()) =
        trial.choose(probe, way, "in.mp4", File("trial.ts")) { trials++ }

    @Test
    fun theChipIsUsedWhenItIsClearlyFaster() = runTest {
        assertEquals(Av1Decoder.CHIP, choose().decoder)
        assertEquals(1, trials)
        assertEquals(2, commands.size)
    }

    @Test
    fun theChoiceSaysWhy() = runTest {
        assertEquals(DecoderChoice(Av1Decoder.CHIP, DecoderChoice.Reason.TRIAL, 5000, 4000), choose())
        assertEquals(DecoderChoice(Av1Decoder.CHIP, DecoderChoice.Reason.REMEMBERED), choose())
        trial.chipName = { null }
        assertEquals(DecoderChoice(Av1Decoder.DAV1D, DecoderChoice.Reason.NO_CHIP), choose())
    }

    @Test
    fun aChipThatIsOnlyALittleFasterIsNotUsed() = runTest {
        seconds = mapOf(Av1Decoder.DAV1D to 100L, Av1Decoder.CHIP to 91L)
        assertEquals(Av1Decoder.DAV1D, choose().decoder)
    }

    @Test
    fun theSecondVideoOfAKindGetsNoTrial() = runTest {
        choose()
        assertEquals(Av1Decoder.CHIP, choose().decoder)
        assertEquals(2, commands.size)
        choose(probe(video.copy(width = 1280, height = 720)))
        assertEquals(4, commands.size)
    }

    @Test
    fun aChipThatFailsIsNotUsed() = runTest {
        failing = setOf(Av1Decoder.CHIP)
        assertEquals(Av1Decoder.DAV1D, choose().decoder)
        assertEquals(listOf(Av1Decoder.DAV1D), remembered.values.toList())
    }

    @Test
    fun nothingIsRememberedWhenDav1dFails() = runTest {
        failing = setOf(Av1Decoder.DAV1D, Av1Decoder.CHIP)
        assertEquals(Av1Decoder.DAV1D, choose().decoder)
        assertEquals(emptyMap<String, String>(), remembered)
    }

    @Test
    fun aChipThatFailedInTheJobIsNotChosenAgain() = runTest {
        choose()
        trial.chipFailed(probe(), way)
        assertEquals(Av1Decoder.DAV1D, choose().decoder)
        assertEquals(2, commands.size)
    }

    @Test
    fun noTrialForAShortVideoAPhoneWithoutAChipOrAnotherFormat() = runTest {
        assertEquals(DecoderChoice(Av1Decoder.DAV1D, DecoderChoice.Reason.SHORT_VIDEO), choose(probe(length = 119.0)))
        assertNull(choose(probe(video.copy(codecName = "hevc"))).decoder)
        trial.chipName = { null }
        assertEquals(Av1Decoder.DAV1D, choose().decoder)
        assertEquals(0, trials)
        assertEquals(0, commands.size)
    }
}

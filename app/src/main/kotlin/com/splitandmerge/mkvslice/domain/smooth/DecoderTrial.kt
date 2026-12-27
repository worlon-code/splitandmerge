package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.BuildConfig
import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.engine.EngineEvent
import com.splitandmerge.mkvslice.engine.FfmpegEngine
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

/**
 * Says which AV1 decoder a job uses. Where the phone has a chip for it, a short piece of the video is encoded
 * once with each, and the faster one is remembered for videos of the same kind.
 */
class DecoderTrial @Inject constructor(
    private val ffmpegEngine: FfmpegEngine,
    private val settingsRepository: SettingsRepository
) {

    internal var hasChip: (StreamInfo) -> Boolean = { Av1Decoder.chipTakes(it.width ?: 0, it.height ?: 0) }
    internal var clock: () -> Long = System::nanoTime

    /**
     * FFmpeg's name of the decoder for [probe], or null when FFmpeg can choose by itself. [output] is a file
     * that the trial may write, and [onTrial] is called when a trial starts, which takes a while.
     */
    suspend fun choose(probe: ProbeResult, way: SmoothWay, source: String, output: File, onTrial: () -> Unit): String? {
        val video = SmoothCommand.mainVideo(probe.streams)
        if (video.codecName != "av1") return null
        if (probe.format.durationSeconds < SHORTEST_SECONDS || !hasChip(video)) return Av1Decoder.DAV1D

        val kind = kind(video, way)
        settingsRepository.getAv1Decoder(kind)?.let { return it }

        onTrial()
        val dav1d = time(Av1Decoder.DAV1D, probe, way, source, output)
        val chip = time(Av1Decoder.CHIP, probe, way, source, output)
        val choice = Av1Decoder.faster(dav1d, chip)
        Timber.i("Trial: dav1d took %s ms, the chip %s ms, so %s", dav1d?.div(MILLION), chip?.div(MILLION), choice)
        // When dav1d failed, something else is wrong, and the next video gets a new trial
        if (dav1d != null) settingsRepository.setAv1Decoder(kind, choice)
        return choice
    }

    /** For the chip that was chosen and then failed. */
    suspend fun chipFailed(probe: ProbeResult, way: SmoothWay) {
        settingsRepository.setAv1Decoder(kind(SmoothCommand.mainVideo(probe.streams), way), Av1Decoder.DAV1D)
    }

    /** An update of the app can bring another FFmpeg, so it is part of what is remembered. */
    private fun kind(video: StreamInfo, way: SmoothWay) = listOf(
        "${video.width}x${video.height}", video.frameRate?.roundToInt(), video.pixelFormat, way.codec, BuildConfig.VERSION_CODE
    ).joinToString("_")

    /** How long the piece took with [decoder], or null when it did not work. */
    private suspend fun time(
        decoder: String, probe: ProbeResult, way: SmoothWay, source: String, output: File
    ): Long? {
        val command = SmoothCommand.encodePicture(
            source = source,
            output = output.absolutePath,
            streams = probe.streams,
            codec = way.codec,
            videoBitsPerSecond = way.bitsPerSecond,
            decoder = decoder,
            // The start of a film is often black, which says little
            part = SmoothCommand.Part(start = probe.format.durationSeconds / 2, length = PIECE_SECONDS)
        )
        val start = clock()
        var exitCode = -1
        try {
            withTimeoutOrNull(LIMIT_SECONDS.seconds) {
                ffmpegEngine.execute(command).collect { if (it is EngineEvent.Completed) exitCode = it.exitCode }
            }
            return (clock() - start).takeIf { exitCode == 0 }
        } finally {
            output.delete()
        }
    }

    companion object {
        private const val SHORTEST_SECONDS = 120.0
        private const val PIECE_SECONDS = 10
        private const val LIMIT_SECONDS = 60
        private const val MILLION = 1_000_000
    }
}

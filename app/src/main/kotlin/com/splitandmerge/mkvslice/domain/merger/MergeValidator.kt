package com.splitandmerge.mkvslice.domain.merger

import com.splitandmerge.mkvslice.engine.FfprobeEngine
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MergeValidator @Inject constructor(
    private val ffprobeEngine: FfprobeEngine
) {
    suspend fun validate(partUris: List<String>) {
        if (partUris.isEmpty()) throw IllegalArgumentException("No parts provided for merge.")
        if (partUris.size == 1) return // Nothing to validate against if there's only one part

        val probes = partUris.map { uri -> ffprobeEngine.probe(uri) }
        val reference = probes.first()

        for (i in 1 until probes.size) {
            val current = probes[i]
            
            // Check stream count
            if (reference.streams.size != current.streams.size) {
                throw IllegalStateException("Part 1 has ${reference.streams.size} tracks, Part ${i + 1} has ${current.streams.size}.")
            }

            // Check codec compatibility for all streams
            reference.streams.forEachIndexed { index, refStream ->
                val curStream = current.streams[index]
                
                if (refStream.codecType != curStream.codecType) {
                    throw IllegalStateException("Track $index is ${refStream.codecType} in Part 1 and ${curStream.codecType} in Part ${i + 1}.")
                }
                
                if (refStream.codecName != curStream.codecName) {
                    throw IllegalStateException("Track $index (${refStream.codecType}) is ${refStream.codecName.uppercase()} in Part 1 and ${curStream.codecName.uppercase()} in Part ${i + 1}.")
                }

                // For video, resolution must match
                if (refStream.codecType == "video") {
                    if (refStream.width != curStream.width || refStream.height != curStream.height) {
                        throw IllegalStateException("The picture is ${refStream.width} × ${refStream.height} in Part 1 and ${curStream.width} × ${curStream.height} in Part ${i + 1}.")
                    }
                }
                
                // For audio, channels and sample rate generally should match to avoid glitching during concat copy
                if (refStream.codecType == "audio") {
                    if (refStream.channels != curStream.channels) {
                        throw IllegalStateException("Track $index (audio) has ${refStream.channels} channels in Part 1 and ${curStream.channels} in Part ${i + 1}.")
                    }
                    if (refStream.sampleRate != curStream.sampleRate) {
                        throw IllegalStateException("Track $index (audio) has ${refStream.sampleRate} Hz in Part 1 and ${curStream.sampleRate} Hz in Part ${i + 1}.")
                    }
                }
            }
        }
    }
}

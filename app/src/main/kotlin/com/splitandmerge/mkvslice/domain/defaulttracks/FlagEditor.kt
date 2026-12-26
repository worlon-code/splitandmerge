package com.splitandmerge.mkvslice.domain.defaulttracks

import com.splitandmerge.mkvslice.domain.defaulttracks.model.*
import java.io.IOException

class FlagEditor {

    companion object {
        private const val TRACKS_ID_LEN = 4
        private const val NO_ROOM = "no-void-for-insert"

        fun getVintWidth(value: Long): Int {
            if (value < 0) throw IllegalArgumentException("Negative VINT value: $value")
            var limit = 127L
            var width = 1
            while (width <= 8) {
                // All value bits set means "unknown size", so the limit itself needs one more byte.
                if (value < limit) return width
                limit = (limit shl 7) or 127L
                width++
            }
            return 8
        }

        fun encodeVint(value: Long, width: Int): ByteArray {
            val buf = ByteArray(width)
            var valTemp = value
            for (i in width - 1 downTo 1) {
                buf[i] = (valTemp and 0xFF).toByte()
                valTemp = valTemp ushr 8
            }
            val marker = 1 shl (8 - width)
            buf[0] = ((valTemp and (marker - 1).toLong()) or marker.toLong()).toByte()
            return buf
        }
    }

    class Replacement(val origStart: Long, val origEnd: Long, val newBytes: ByteArray)

    fun planEdits(parsed: ParsedMkv, spec: EditSpec): EditPlan {
        if (parsed.docType != "matroska" && parsed.docType != "webm") {
            return EditPlan(emptyList(), WriteStrategy.SKIPPED, "Unsupported DocType: ${parsed.docType}")
        }
        if (parsed.multiSegment) {
            return EditPlan(emptyList(), WriteStrategy.SKIPPED, "multi-Segment file not supported")
        }
        
        // Verify segment and cluster constraints
        if (parsed.firstClusterOffset == null) {
            return EditPlan(emptyList(), WriteStrategy.SKIPPED, "No Cluster element found")
        }
        if (parsed.tracksOffset == null) {
            return EditPlan(emptyList(), WriteStrategy.SKIPPED, "Tracks element not found")
        }
        if (parsed.tracksOffset > parsed.firstClusterOffset) {
            return EditPlan(emptyList(), WriteStrategy.SKIPPED, "Tracks element found after first Cluster")
        }

        // 1. Separate tracks into audio and subtitle groups
        val audioTracks = parsed.tracks.filter { it.trackType == 2 }
        val subTracks = parsed.tracks.filter { it.trackType == 17 }

        // A video without sound has no audio track to choose, but its subtitles can still be set
        val chosenAudioExists = audioTracks.isEmpty() || audioTracks.any { it.trackNumber == spec.defaultAudioTrackNumber }
        if (!chosenAudioExists) {
            return EditPlan(emptyList(), WriteStrategy.SKIPPED, "chosen-track-not-found")
        }
        if (spec.defaultSubtitleTrackNumber != null) {
            val chosenSubExists = subTracks.any { it.trackNumber == spec.defaultSubtitleTrackNumber }
            if (!chosenSubExists) {
                return EditPlan(emptyList(), WriteStrategy.SKIPPED, "chosen-track-not-found")
            }
        }

        val trackEdits = mutableListOf<TrackEditRequirement>()

        // Process audio tracks
        for (track in audioTracks) {
            val desiredDefault = if (track.trackNumber == spec.defaultAudioTrackNumber) 1 else 0
            
            // Evaluated before any value comparison
            val defaultGate = checkFlagGates(track.flagDefault, track.flagDefaultOffset, "FlagDefault")
            if (defaultGate != null) return EditPlan(emptyList(), WriteStrategy.SKIPPED, defaultGate)

            if (track.flagDefaultOffset != null) {
                // present
                if (track.flagDefault != desiredDefault) {
                    trackEdits.add(TrackEditRequirement.PathA(track, "FlagDefault", track.flagDefaultOffset, desiredDefault))
                }
            } else {
                // absent
                if (desiredDefault != 1) { // implied is 1, so desired != implied
                    trackEdits.add(TrackEditRequirement.PathB(track, "FlagDefault", 3, byteArrayOf(0x88.toByte(), 0x81.toByte(), 0x00.toByte())))
                }
            }
        }

        // Process subtitle tracks
        val currentSub = subTracks.find { it.flagDefault == 1 }?.trackNumber
        for (track in subTracks) {
            val desiredDefault = if (spec.defaultSubtitleTrackNumber != null && track.trackNumber == spec.defaultSubtitleTrackNumber) 1 else 0
            // Only the chosen subtitle, and the one it takes over from, get another forced flag. A video
            // often has a separate forced track for signs, which is no part of the choice.
            val desiredForced = when (track.trackNumber) {
                spec.defaultSubtitleTrackNumber -> if (spec.forcedSubtitle) 1 else 0
                currentSub -> 0
                else -> track.flagForced
            }

            val defaultGate = checkFlagGates(track.flagDefault, track.flagDefaultOffset, "FlagDefault")
            if (defaultGate != null) return EditPlan(emptyList(), WriteStrategy.SKIPPED, defaultGate)

            val forcedGate = checkFlagGates(track.flagForced, track.flagForcedOffset, "FlagForced")
            if (forcedGate != null) return EditPlan(emptyList(), WriteStrategy.SKIPPED, forcedGate)

            // FlagDefault
            if (track.flagDefaultOffset != null) {
                if (track.flagDefault != desiredDefault) {
                    trackEdits.add(TrackEditRequirement.PathA(track, "FlagDefault", track.flagDefaultOffset, desiredDefault))
                }
            } else {
                if (desiredDefault != 1) {
                    trackEdits.add(TrackEditRequirement.PathB(track, "FlagDefault", 3, byteArrayOf(0x88.toByte(), 0x81.toByte(), 0x00.toByte())))
                }
            }

            // FlagForced
            if (track.flagForcedOffset != null) {
                if (track.flagForced != desiredForced) {
                    trackEdits.add(TrackEditRequirement.PathA(track, "FlagForced", track.flagForcedOffset, desiredForced))
                }
            } else {
                if (desiredForced != 0) {
                    trackEdits.add(TrackEditRequirement.PathB(track, "FlagForced", 4, byteArrayOf(0x55.toByte(), 0xAA.toByte(), 0x81.toByte(), 0x01.toByte())))
                }
            }
        }

        if (trackEdits.isEmpty()) {
            return EditPlan(emptyList(), WriteStrategy.IN_PLACE_PATCH) // no-op short-circuit
        }

        // If we have webm and need a write -> reject
        if (parsed.docType == "webm") {
            return EditPlan(emptyList(), WriteStrategy.SKIPPED, "webm-write-not-supported-in-a0")
        }

        val plan = planFor(parsed, trackEdits)
        if (plan.skipReason != NO_ROOM) return plan
        return planFor(parsed, trackEdits.map { it.insteadOfNoLacing() ?: it })
    }

    /**
     * FFmpeg leaves no room for a missing default flag, but it stores in every track that no lacing is
     * used. That is only a hint: each block of a track says itself whether it is laced. "Not the
     * default track" takes the same three bytes, which differ in the first one only, so it can take
     * the place of the hint.
     */
    private fun TrackEditRequirement.insteadOfNoLacing(): TrackEditRequirement? {
        if (this !is TrackEditRequirement.PathB || fieldName != "FlagDefault") return null
        val offset = track.noLacingOffset ?: return null
        return TrackEditRequirement.PathA(
            track, fieldName, offset, newValue = EbmlReader.FLAG_DEFAULT_ID.toInt(), oldValue = EbmlReader.FLAG_LACING_ID.toInt()
        )
    }

    private fun planFor(parsed: ParsedMkv, trackEdits: List<TrackEditRequirement>): EditPlan {
        val pathAOps = trackEdits.filterIsInstance<TrackEditRequirement.PathA>()
        val pathBOps = trackEdits.filterIsInstance<TrackEditRequirement.PathB>()

        if (pathBOps.isEmpty()) {
            // Path A only
            val fileEdits = pathAOps.map { op ->
                RegionEdit(op.offset, byteArrayOf(op.oldValue.toByte()), byteArrayOf(op.newValue.toByte()), "${op.track.trackNumber} ${op.fieldName}")
            }.sortedBy { it.originalOffset }
            return EditPlan(fileEdits, WriteStrategy.IN_PLACE_PATCH)
        }

        // Path B: insert the missing flags and take the room from Void padding.
        //
        // Several inserts can share one Void, and one track or the Tracks element can grow more than
        // once. Every size field and every Void must therefore be rewritten exactly once, with the
        // summed growth. Two replacements for the same bytes would make the written span longer than
        // the original and overwrite whatever follows it.
        val sharedVoids = parsed.tracks.flatMap { it.voidDonors }
            .filter { it.type == 2 || it.type == 3 }
            .distinctBy { it.offset }

        val replacements = mutableListOf<Replacement>()
        val growthByVoid = mutableMapOf<Long, Long>() // Void offset -> bytes taken from it
        var tracksGrowth = 0L // growth of the Tracks payload, paid for by a type 3 Void

        for ((track, ops) in pathBOps.groupBy { it.track }) {
            val insBytes = ops.fold(ByteArray(0)) { acc, op -> acc + op.insBytes }

            // Type 1: padding inside this very TrackEntry. Its size stays the same.
            val ownVoid = track.voidDonors.find { it.type == 1 && it.payloadSize >= insBytes.size }
            if (ownVoid != null) {
                val shrunk = makeShrunkVoid(ownVoid.headerSize, ownVoid.payloadSize, insBytes.size.toLong())
                replacements.add(Replacement(ownVoid.offset, ownVoid.endOffset(), insBytes + shrunk))
                continue
            }

            // Types 2 and 3: the TrackEntry grows, and its size field may need more bytes too.
            val oldSize = track.trackEntryEnd - track.byteOffset - 1 - track.sizeVintWidth
            val newSize = oldSize + insBytes.size
            val newSizeWidth = maxOf(track.sizeVintWidth, getVintWidth(newSize))
            val growth = insBytes.size.toLong() + (newSizeWidth - track.sizeVintWidth)

            val donor = sharedVoids.find { v ->
                val taken = (growthByVoid[v.offset] ?: 0L) + growth
                val need = if (v.type == 3) taken + tracksSizeFieldGrowth(parsed, taken) else taken
                need <= v.payloadSize
            } ?: return EditPlan(emptyList(), WriteStrategy.SKIPPED, NO_ROOM)

            growthByVoid[donor.offset] = (growthByVoid[donor.offset] ?: 0L) + growth
            if (donor.type == 3) tracksGrowth += growth

            val sizeOffset = track.byteOffset + 1 // the TrackEntry ID is one byte
            replacements.add(Replacement(sizeOffset, sizeOffset + track.sizeVintWidth, encodeVint(newSize, newSizeWidth)))
            replacements.add(Replacement(track.trackEntryEnd, track.trackEntryEnd, insBytes))
        }

        if (tracksGrowth > 0L) {
            val sizeOffset = parsed.tracksOffset!! + TRACKS_ID_LEN
            val newSize = tracksPayloadSize(parsed) + tracksGrowth
            val newWidth = maxOf(parsed.tracksSizeVintWidth, getVintWidth(newSize))
            replacements.add(Replacement(sizeOffset, sizeOffset + parsed.tracksSizeVintWidth, encodeVint(newSize, newWidth)))
        }

        for (void in sharedVoids) {
            val taken = growthByVoid[void.offset] ?: continue
            val need = if (void.type == 3) taken + tracksSizeFieldGrowth(parsed, taken) else taken
            replacements.add(
                Replacement(void.offset, void.endOffset(), makeShrunkVoid(void.headerSize, void.payloadSize, need))
            )
        }

        // Add Path A flips as replacements
        for (op in pathAOps) {
            replacements.add(Replacement(op.offset, op.offset + 1, byteArrayOf(op.newValue.toByte())))
        }

        // An insert (zero original bytes) can start where a Void starts, and has to come first.
        val sortedReps = replacements.sortedWith(compareBy({ it.origStart }, { it.origEnd }))

        // Never hand out a plan that would change the number of bytes or touch the same bytes twice.
        val overlaps = sortedReps.zipWithNext().any { (a, b) -> b.origStart < a.origEnd }
        val sizeDelta = sortedReps.sumOf { it.newBytes.size - (it.origEnd - it.origStart) }
        if (overlaps || sizeDelta != 0L) {
            return EditPlan(emptyList(), WriteStrategy.SKIPPED, "unsafe-edit-plan")
        }

        // The engine reads the span from the first to the last replacement, applies them in memory
        // and writes the span back in one go.
        val fileEdits = sortedReps.map { rep ->
            RegionEdit(rep.origStart, ByteArray((rep.origEnd - rep.origStart).toInt()), rep.newBytes, "${rep.origStart}-${rep.origEnd}")
        }

        return EditPlan(fileEdits, WriteStrategy.VOID_REUSE)
    }

    private fun checkFlagGates(value: Int, offset: Long?, fieldName: String): String? {
        if (offset != null) {
            if (value == -1) return "multi-byte $fieldName not supported"
            if (value == -2) return "zero-length $fieldName not supported"
        }
        return null
    }

    private fun VoidDonor.endOffset(): Long = offset + headerSize + payloadSize

    private fun tracksPayloadSize(parsed: ParsedMkv): Long =
        parsed.tracksSize!! - TRACKS_ID_LEN - parsed.tracksSizeVintWidth

    /** Extra bytes the size field of Tracks needs once its payload has grown by [growth]. */
    private fun tracksSizeFieldGrowth(parsed: ParsedMkv, growth: Long): Int =
        maxOf(0, getVintWidth(tracksPayloadSize(parsed) + growth) - parsed.tracksSizeVintWidth)

    private fun makeShrunkVoid(headerSize: Int, oldPayloadSize: Long, need: Long): ByteArray {
        val newPayloadSize = oldPayloadSize - need
        if (newPayloadSize < 0) {
            throw IOException("Negative Void payload size: $oldPayloadSize - $need")
        }
        return byteArrayOf(0xEC.toByte()) + encodeVint(newPayloadSize, headerSize - 1) + ByteArray(newPayloadSize.toInt())
    }
}

sealed class TrackEditRequirement(val track: TrackInfo, val fieldName: String) {
    class PathA(track: TrackInfo, fieldName: String, val offset: Long, val newValue: Int, val oldValue: Int = 0) : TrackEditRequirement(track, fieldName)
    class PathB(track: TrackInfo, fieldName: String, val insLen: Int, val insBytes: ByteArray) : TrackEditRequirement(track, fieldName)
}

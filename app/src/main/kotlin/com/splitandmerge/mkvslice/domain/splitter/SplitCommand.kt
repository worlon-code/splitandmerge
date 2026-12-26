package com.splitandmerge.mkvslice.domain.splitter

import com.splitandmerge.mkvslice.domain.merger.MergePlan
import com.splitandmerge.mkvslice.domain.tracks.AttachedFile
import com.splitandmerge.mkvslice.domain.tracks.AttachedFiles
import com.splitandmerge.mkvslice.domain.tracks.SubtitleTracks
import com.splitandmerge.mkvslice.engine.StreamInfo
import java.util.Locale

object SplitCommand {
    /**
     * FFmpeg command that copies one part, from [startSec] to [endSec], without re-encoding.
     * Both times are timestamps as stored in the source, and [startSec] is on a keyframe.
     * [streams] are the source's tracks, and the ones in [leftOut] don't go into the part.
     * [keepsNextKeyframe] is for a part whose last pictures can need the next part's first one.
     */
    fun build(
        source: String,
        output: String,
        startSec: Double,
        endSec: Double,
        isLastPart: Boolean,
        streams: List<StreamInfo> = emptyList(),
        covers: List<AttachedFile> = emptyList(),
        leftOut: Set<Int> = emptySet(),
        keepsNextKeyframe: Boolean = true
    ): List<String> = buildList {
        val from = cutTime(startSec)
        val kept = streams.filter { it.index !in leftOut }
        add("-hide_banner"); add("-y")
        // Keyframe times are absolute. Without this, FFmpeg adds the file's own start time to
        // them, and a source that doesn't start at 0 (.ts, a part made by this app) is cut in
        // the wrong place.
        add("-seek_timestamp"); add("1")
        // The first part starts where the file does. The first bit of sound in an MP4 can be stored a
        // little before 0, and looking for 0 would skip it.
        if (from > 0.0) { add("-ss"); add(seconds(from)) }
        add("-i"); add(source)
        // The last part runs to the end of the file: the reported duration can fall short of it.
        if (!isLastPart) {
            add("-t"); add(seconds(cutTime(endSec) - from))
        }
        // Every track but data tracks, which Matroska can't hold (MP4 keeps chapters in one).
        add("-map"); add("0")
        add("-map"); add("-0:d?")
        // A copied cover would become a video track, so it is attached as a file instead
        streams.filter { it.isCover }.forEach { add("-map"); add("-0:${it.index}") }
        leftOut.sorted().forEach { add("-map"); add("-0:$it") }
        add("-c"); add("copy")
        addAll(SubtitleTracks.conversionArguments(kept))
        // FFmpeg seeks to the keyframe before the one asked for when a video has B-frames, and
        // would copy that whole extra stretch, which then plays twice after a merge.
        if (startSec > 0.0) {
            add("-copypriorss"); add("0")
            // That only covers copied tracks. A converted subtitle from before the cut is in the
            // last part already, and here its time would push the whole part back.
            kept.filter { it.codecType == "subtitle" }.forEachIndexed { i, stream ->
                if (SubtitleTracks.isConverted(stream)) { add("-bsf:s:$i"); add("noise=drop=$EARLY_TEXT") }
            }
        }
        pictureFilter(startSec, endSec, isLastPart, keepsNextKeyframe)?.let { add("-bsf:v"); add(it) }
        add("-avoid_negative_ts"); add("make_zero")
        add("-map_metadata"); add("0")
        add("-map_chapters"); add("0")
        // Lets a merge put the next part at its exact place. Empty removes the tag, which the
        // source has when it is a part itself.
        val firstPicture = if (startSec > 0.0) startSec else {
            streams.firstOrNull { it.codecType == "video" && !it.isCover }?.startTime ?: 0.0
        }
        add("-metadata")
        add("${MergePlan.PART_SECONDS_TAG}=" + if (isLastPart) "" else seconds(endSec - firstPicture))
        addAll(AttachedFiles.attachArguments(covers, existing = streams.count { it.codecType == "attachment" }))
        add("-f"); add("matroska")
        add(output)
    }

    /**
     * Keyframe times come rounded to a millionth of a second, and MP4 and TS store finer ones. A
     * time that was rounded up lies after its own keyframe, and FFmpeg would then leave out
     * everything up to the next one. Both ends of a part move, so no sound is lost or doubled.
     */
    private fun cutTime(sec: Double): Double = if (sec > 0.0) maxOf(0.0, sec - ROUNDING_MARGIN_SEC) else 0.0

    /**
     * Drops the pictures that belong to the parts next to this one. A video is stored in decoding
     * order, so around each keyframe there are pictures that are shown on the other side of it.
     *
     * In many HEVC films the last pictures of a part need the next part's keyframe, which is then in
     * both parts. A merge takes the second copy out ([MergePlan]).
     */
    private fun pictureFilter(startSec: Double, endSec: Double, isLastPart: Boolean, keepsNextKeyframe: Boolean): String? {
        val early = "lt($PICTURE_TIME\\,-0.001)".takeIf { startSec > 0.0 }
        val late = "gte($PICTURE_TIME\\,${seconds(endSec - startSec - 0.001)})${if (keepsNextKeyframe) "*not(key)" else ""}"
            .takeIf { !isLastPart }
        return listOfNotNull(early, late).joinToString("+").ifEmpty { null }?.let { "noise=drop=$it" }
    }

    /**
     * The time of a picture in seconds. FFmpeg hands the filter times in the unit of the file it
     * writes, which is a thousandth of a second in Matroska, but its `tb` is the unit of the source.
     * With `tb`, the filter let pictures through in every MP4 and TS file.
     */
    private const val PICTURE_TIME = "pts*0.001"

    /** True for a text from before the start of the part, whatever unit its time is in. */
    private const val EARLY_TEXT = "lt(pts\\,-1)"

    private const val ROUNDING_MARGIN_SEC = 0.000005

    private fun seconds(value: Double): String = String.format(Locale.US, "%.6f", value)
}

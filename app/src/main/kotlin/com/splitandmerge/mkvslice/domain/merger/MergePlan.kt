package com.splitandmerge.mkvslice.domain.merger

import com.splitandmerge.mkvslice.domain.tracks.AttachedFile
import com.splitandmerge.mkvslice.domain.tracks.AttachedFiles
import com.splitandmerge.mkvslice.domain.tracks.SubtitleTracks
import com.splitandmerge.mkvslice.engine.ChapterInfo
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Works out how to join the [parts] so that the result has everything the original had: exact
 * times, chapters, track settings, attached files and tags. FFmpeg's joiner carries none of these
 * over by itself.
 *
 * @param namedLikeOurs the files are named like parts that this app writes. Parts from version
 *   0.0.16 and earlier have no other mark.
 */
class MergePlan(private val parts: List<ProbeResult>, namedLikeOurs: Boolean = false) {

    init { require(parts.isNotEmpty()) { "Nothing to merge" } }

    val firstPart: ProbeResult get() = parts.first()

    /** The files are parts of one video, not separate videos that the user strings together. */
    private val splitByThisApp = namedLikeOurs || parts.any { it.exactLength() != null }

    /** Every track but covers, which are attached as files. */
    val tracks: List<StreamInfo> = parts.first().streams.filter {
        (it.codecType == "video" && !it.isCover) || it.codecType == "audio" || it.codecType == "subtitle"
    }

    /**
     * How far after a part starts the next one has to start, in seconds. Null when that isn't known,
     * and always for the last part. FFmpeg then starts the next part where the longest track of this
     * one ended, which is right for separate videos and a little late for parts of one video.
     */
    val offsetsToNext: List<Double?> = parts.mapIndexed { i, part ->
        val next = parts.getOrNull(i + 1) ?: return@mapIndexed null
        // FFmpeg lines up the parts' earliest tracks. What has to line up is the video.
        val videoDelay = part.videoStart() - part.format.startTime
        val nextVideoDelay = next.videoStart() - next.format.startTime
        val length = part.exactLength()
            ?: part.takeIf { splitByThisApp }?.measuredEnd()?.let { it - part.videoStart() }
            ?: return@mapIndexed null
        (length + videoDelay - nextVideoDelay).takeIf { it > 0 }
    }

    /** Length of each part, for the progress display. */
    val lengths: List<Double> = parts.mapIndexed { i, part -> offsetsToNext[i] ?: part.format.durationSeconds }

    val totalSeconds: Double = lengths.sum()

    /** The chapters of all parts, moved to where they are in the merged video. */
    val chapters: List<ChapterInfo> = buildList {
        var partStart = 0.0
        parts.forEachIndexed { i, part ->
            // In a part of a video, chapter times count from the first picture
            val zero = partStart - part.format.startTime + if (splitByThisApp) part.videoStart() else 0.0
            part.chapters.forEachIndexed { c, chapter ->
                val start = (zero + chapter.startSeconds).coerceAtLeast(0.0)
                val end = (zero + chapter.endSeconds).coerceAtLeast(start)
                val previous = lastOrNull()
                val continues = splitByThisApp && c == 0 && i > 0 && previous != null &&
                    chapter.startSeconds < CUT_TOLERANCE_SEC &&
                    abs(previous.endSeconds - start) < CUT_TOLERANCE_SEC &&
                    previous.title == chapter.title
                if (continues) {
                    // The split cut this chapter in two
                    set(lastIndex, previous!!.copy(endSeconds = end))
                } else {
                    add(ChapterInfo(start, end, chapter.title))
                }
            }
            partStart += lengths[i]
        }
    }

    /** Tags and chapters in FFmpeg's own text format. The joiner drops both. */
    fun metadataFile(): String = buildString {
        append(";FFMETADATA1\n")
        parts.first().format.tags
            .filterKeys { key -> TAGS_ABOUT_THE_FILE_ITSELF.none { it.equals(key, ignoreCase = true) } }
            .forEach { (key, value) -> append(escape(key)).append('=').append(escape(value)).append('\n') }
        for (chapter in chapters) {
            append("[CHAPTER]\nTIMEBASE=1/1000000\n")
            append("START=").append((chapter.startSeconds * 1_000_000).roundToLong()).append('\n')
            append("END=").append((chapter.endSeconds * 1_000_000).roundToLong()).append('\n')
            chapter.title?.let { append("title=").append(escape(it)).append('\n') }
        }
    }

    /** Joins the files in [listFile]. [metadataFile] holds the text of [MergePlan.metadataFile]. */
    fun command(
        listFile: String,
        metadataFile: String,
        output: String,
        attached: List<AttachedFile> = emptyList()
    ): List<String> = buildList {
        add("-hide_banner"); add("-y")
        add("-f"); add("concat")
        add("-safe"); add("0")
        add("-i"); add(listFile)
        if (tracks.isEmpty()) {
            // The part couldn't be examined, so take every track of the three kinds that can be joined
            listOf("0:v?", "0:a?", "0:s?").forEach { add("-map"); add(it) }
            add("-c"); add("copy")
            add(output)
            return@buildList
        }
        add("-f"); add("ffmetadata")
        add("-i"); add(metadataFile)
        tracks.forEach { add("-map"); add("0:${it.index}") }
        add("-map_metadata"); add("1")
        add("-map_chapters"); add("1")
        add("-c"); add("copy")
        if (splitByThisApp && parts.size > 1) { add("-bsf:v"); add("noise=drop=$SECOND_COPY") }
        addAll(SubtitleTracks.conversionArguments(tracks))
        // Without these, FFmpeg picks the default tracks itself and drops "forced"
        tracks.forEachIndexed { i, track ->
            add("-disposition:$i")
            add(KEPT_DISPOSITIONS.filter { track.disposition[it] == 1 }.joinToString("+").ifEmpty { "0" })
        }
        addAll(AttachedFiles.attachArguments(attached))
        add(output)
    }

    private fun ProbeResult.videoStart(): Double =
        streams.firstOrNull { it.codecType == "video" && !it.isCover }?.startTime ?: format.startTime

    /** The length this app wrote into the part when it split the video. */
    private fun ProbeResult.exactLength(): Double? =
        format.tags.entries.firstOrNull { it.key.equals(PART_SECONDS_TAG, ignoreCase = true) }
            ?.value?.toDoubleOrNull()?.takeIf { it > 0 }

    /**
     * When a part from version 0.0.16 or earlier ends. That app copied a few pictures too many into
     * each part, so where the picture runs on a little after the sound, the sound is right.
     */
    private fun ProbeResult.measuredEnd(): Double? {
        val video = streams.firstOrNull { it.codecType == "video" && !it.isCover }?.endTime
        val audio = streams.filter { it.codecType == "audio" }.mapNotNull { it.endTime }.maxOrNull()
        if (video == null || audio == null) return video ?: audio
        return if (video - audio in 0.0..EXTRA_PICTURES_SEC) audio else maxOf(video, audio)
    }

    companion object {
        /** Written into every part but the last: the exact time from its start to the next part's. */
        const val PART_SECONDS_TAG = "MKVSLICE_PART_SECONDS"

        /**
         * True for a keyframe at the same time as the keyframe before it, with nothing later in between.
         * That is the picture at a cut that the parts on both sides have. Variable 0 is the time of the
         * last keyframe, in thousandths of a second and moved so that it is never 0, and -1 once a later
         * picture has come. FFmpeg keeps the variable from one picture to the next.
         */
        private const val SECOND_COPY =
            "if(key\\,lt(abs(ld(0)-pts-1000000)\\,3.5)+0*st(0\\,pts+1000000)\\," +
                "0*if(gt(pts+1000000\\,ld(0))\\,st(0\\,-1)\\,0))"

        private const val CUT_TOLERANCE_SEC = 0.5
        private const val EXTRA_PICTURES_SEC = 0.25

        /** They describe the part, and would be wrong for the merged video. */
        private val TAGS_ABOUT_THE_FILE_ITSELF = listOf(
            PART_SECONDS_TAG, "encoder", "duration", "major_brand", "minor_version", "compatible_brands"
        )

        private val KEPT_DISPOSITIONS = listOf(
            "default", "dub", "original", "comment", "lyrics", "karaoke", "forced",
            "hearing_impaired", "visual_impaired", "clean_effects", "captions", "descriptions"
        )

        private fun escape(text: String): String = buildString {
            for (c in text) {
                if (c == '=' || c == ';' || c == '#' || c == '\\' || c == '\n') append('\\')
                append(c)
            }
        }
    }
}

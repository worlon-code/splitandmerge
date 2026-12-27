package com.splitandmerge.mkvslice.ui.progress

import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.PartStatus
import com.splitandmerge.mkvslice.domain.progress.JobPhaseHint
import com.splitandmerge.mkvslice.ui.filedetails.clock
import com.splitandmerge.mkvslice.util.format.formatFileSize

enum class PieceState { WAITING, RUNNING, DONE, FAILED }

/** A part of the video, or a step of a job that has no parts. [label] is short, for a small block. */
data class Piece(val label: String, val name: String, val note: String, val state: PieceState)

/** What a job is made of, in the order it is done. Empty while that isn't known. */
internal fun piecesOf(job: JobEntity, parts: List<PartEntity>, hint: JobPhaseHint?, isExactMerge: Boolean): List<Piece> {
    val total = job.totalParts ?: job.requestedParts ?: 0
    return when (job.type) {
        JobType.SPLIT -> splitPieces(job, parts, if (hint == JobPhaseHint.Analyzing && parts.isEmpty()) 0 else total)
        JobType.MERGE -> if (isExactMerge) exactPieces(job, parts) else steps(job, mergeStep(job.progressPct), MERGE_STEPS)
        // Once it has stopped, nothing tells at which step that was
        JobType.SMOOTH -> if (job.status == JobStatus.FAILED) emptyList() else steps(job, smoothStep(hint), SMOOTH_STEPS)
        JobType.SET_DEFAULT_TRACKS -> emptyList()
    }
}

private fun splitPieces(job: JobEntity, parts: List<PartEntity>, total: Int): List<Piece> {
    val current = currentPart(parts, total)
    return (1..total).map { number ->
        val part = parts.firstOrNull { it.index == number }
        val state = when {
            part?.status == PartStatus.DONE -> PieceState.DONE
            number == current -> job.status.ofCurrent()
            else -> PieceState.WAITING
        }
        val note = when (state) {
            PieceState.DONE -> listOfNotNull(
                part?.takeIf { it.endSec > it.startSec }?.let { "${clock(it.startSec)} to ${clock(it.endSec)}" },
                part?.sizeBytes?.takeIf { it > 0 }?.let(::formatFileSize),
                "done"
            ).joinToString(" · ")
            PieceState.RUNNING -> "writing"
            PieceState.WAITING -> "waiting"
            PieceState.FAILED -> "not finished"
        }
        Piece("$number", "Part $number", note, state)
    }
}

private fun exactPieces(job: JobEntity, parts: List<PartEntity>): List<Piece> {
    val current = partAt(job.progressPct, parts.size, of = 100)
    return parts.mapIndexed { index, part ->
        val state = stateOf(index + 1, current, job.status)
        Piece("${index + 1}", part.name, wordFor(state, "being joined"), state)
    }
}

private val MERGE_STEPS = listOf("Copy" to "Copying the parts", "Join" to "Joining them", "Save" to "Saving the new file")
private val SMOOTH_STEPS = listOf(
    "Look" to "Looking at the video",
    "Check" to "Checking the fastest way on this phone",
    "Picture" to "Re-encoding the picture",
    "Tracks" to "Putting the tracks together"
)

private fun mergeStep(pct: Int) = if (pct < 33) 1 else if (pct < 66) 2 else 3

private fun smoothStep(hint: JobPhaseHint?) = when (hint) {
    JobPhaseHint.Analyzing -> 1
    JobPhaseHint.Checking -> 2
    null -> 3
    JobPhaseHint.Finalizing -> 4
}

private fun steps(job: JobEntity, current: Int, names: List<Pair<String, String>>) = names.mapIndexed { index, (label, name) ->
    val state = stateOf(index + 1, current, job.status)
    Piece(label, name, wordFor(state, "now"), state)
}

private fun stateOf(number: Int, current: Int, status: JobStatus) = when {
    status == JobStatus.QUEUED -> PieceState.WAITING
    status == JobStatus.DONE || number < current -> PieceState.DONE
    number == current -> status.ofCurrent()
    else -> PieceState.WAITING
}

private fun JobStatus.ofCurrent() = when (this) {
    JobStatus.RUNNING -> PieceState.RUNNING
    JobStatus.FAILED -> PieceState.FAILED
    JobStatus.DONE -> PieceState.DONE
    JobStatus.QUEUED, JobStatus.CANCELLED -> PieceState.WAITING
}

private fun wordFor(state: PieceState, running: String) = when (state) {
    PieceState.DONE -> "done"
    PieceState.RUNNING -> running
    PieceState.WAITING -> "waiting"
    PieceState.FAILED -> "not finished"
}

/** Which part a merge is at, when [of] percent is the end of the parts. */
internal fun partAt(pct: Int, totalParts: Int, of: Int) = (pct * totalParts / of + 1).coerceIn(1, totalParts.coerceAtLeast(1))

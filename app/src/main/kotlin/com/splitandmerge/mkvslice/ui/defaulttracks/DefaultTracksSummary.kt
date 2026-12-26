package com.splitandmerge.mkvslice.ui.defaulttracks

/** A file of the batch that was not changed, and why, in plain words. */
data class UnchangedFile(val name: String, val why: String)

/** How the files of one batch ended. Every ticked file is counted exactly once. */
data class DefaultTracksSummary(
    val updated: Int,
    val alreadyRight: Int,
    val skipped: Int,
    val failed: Int,
    val needsALook: Int,
    val notMkv: Int,
    val problems: List<UnchangedFile>
)

private val NEEDS_A_LOOK = setOf("PARTIAL", "NEEDS_MANUAL_REVIEW")

fun summarize(files: List<FileRowState>): DefaultTracksSummary {
    val batch = files.filter { it.isMkv && it.isChecked }
    // The files that may need the user's help come first
    val problems = batch.filter { it.status in NEEDS_A_LOOK } +
        batch.filter { it.status == "FAILED" } +
        batch.filter { it.status !in NEEDS_A_LOOK && it.status !in setOf("DONE", "UNCHANGED", "FAILED") }
    return DefaultTracksSummary(
        updated = batch.count { it.status == "DONE" },
        alreadyRight = batch.count { it.status == "UNCHANGED" },
        skipped = problems.count { it.status != "FAILED" && it.status !in NEEDS_A_LOOK },
        failed = batch.count { it.status == "FAILED" },
        needsALook = batch.count { it.status in NEEDS_A_LOOK },
        notMkv = files.count { !it.isMkv },
        problems = problems.map { UnchangedFile(it.displayName, whyNotChanged(it.status, it.reason)) }
    )
}

/** Why a whole job failed, in the words that the summary uses. [reasons] has one for each file it tried. */
fun whyJobFailed(reasons: List<String>): String = when {
    reasons.size == 1 -> reasons.single()
    reasons.distinct().size == 1 -> "None of the files could be changed. ${reasons.first()}"
    else -> "None of the files could be changed."
}

/** Turns the short codes of the engine and the file check into words. */
fun whyNotChanged(status: String, reason: String): String = when {
    status in NEEDS_A_LOOK ->
        "The change stopped half-way and could not be undone. Check that this video still plays."
    status == "FAILED" && "rolled-back" in reason ->
        "The change did not work, so it was undone. The video is as it was."
    status == "PENDING" || reason == "canceled" -> "Not started, because the job was cancelled."
    reason == "no-void-for-insert" -> "The file has no spare room to store this change."
    reason == "webm-write-not-supported-in-a0" || reason.startsWith("Unsupported DocType") ->
        "Only MKV files can be changed."
    reason == "chosen-track-not-found" -> "The chosen track is not in this file."
    reason == "content-signature-mismatch" -> "The file changed while the app was working on it."
    reason == "provider-rejects-r" || reason == "read-failed" || reason.startsWith("signature-read") ->
        "The file could not be read."
    "provider-rejects-rw" in reason || reason.startsWith("write-exception") ->
        "The app could not write to this file where it is stored."
    status == "FAILED" -> "The change did not work."
    else -> "The way this file is built is not supported."
}

/** What a row of the list says about its file: the matcher's own words, or the code of a check in words. */
fun rowNote(status: String, reason: String): String = when {
    reason.isBlank() || reason == "not-mkv" -> ""
    reason == "read-failed" || reason.startsWith("analyze-failed") -> "The file could not be read."
    else -> reason
}

package com.splitandmerge.mkvslice.util.log

/** What the job screen says about a failure: no file addresses, and plain words for a full disk. */
fun jobErrorMessage(error: Throwable, fallback: String): String {
    val messages = generateSequence(error) { it.cause }.mapNotNull { it.message }
    if (messages.any { "ENOSPC" in it || "No space left on device" in it }) {
        return "Insufficient storage: the space ran out while the file was being written. " +
            "Free up some space, then try again."
    }
    return UriRedactor.redact(error.message ?: fallback)
}

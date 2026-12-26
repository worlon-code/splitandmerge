package com.splitandmerge.mkvslice.ui.defaulttracks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultTracksSummaryTest {

    private fun file(status: String, reason: String = "", isChecked: Boolean = true, isMkv: Boolean = true) =
        FileRowState("content://test/$status$isChecked$isMkv", "$status.mkv", 1L, isMkv, isChecked, status, reason)

    @Test
    fun `every ticked file is counted once`() {
        val batch = listOf("DONE", "UNCHANGED", "SKIPPED", "FAILED", "PARTIAL", "NEEDS_MANUAL_REVIEW", "PENDING").map { file(it) }
        val summary = summarize(batch)
        assertEquals(1, summary.updated)
        assertEquals(1, summary.alreadyRight)
        assertEquals(2, summary.skipped)
        assertEquals(1, summary.failed)
        assertEquals(2, summary.needsALook)
        assertEquals(batch.size, summary.run { updated + alreadyRight + skipped + failed + needsALook })
    }

    @Test
    fun `files outside the batch are not counted as results`() {
        val summary = summarize(
            listOf(file("DONE"), file("UNCHANGED", isChecked = false), file("SKIPPED", "not-mkv", isChecked = false, isMkv = false))
        )
        assertEquals(0, summary.alreadyRight)
        assertEquals(0, summary.skipped)
        assertEquals(1, summary.notMkv)
        assertTrue(summary.problems.isEmpty())
    }

    @Test
    fun `a file whose change could not be undone is named first`() {
        val summary = summarize(
            listOf(
                file("SKIPPED", "no-void-for-insert"), file("DONE"),
                file("FAILED", "verification-failed-rolled-back"), file("NEEDS_MANUAL_REVIEW", "earlier-change-not-undone")
            )
        )
        assertEquals(listOf("NEEDS_MANUAL_REVIEW.mkv", "FAILED.mkv", "SKIPPED.mkv"), summary.problems.map { it.name })
        assertTrue("still plays" in summary.problems.first().why)
        assertTrue("as it was" in summary.problems[1].why)
    }

    @Test
    fun `a failed job says what the summary says`() {
        val noRoom = whyNotChanged("SKIPPED", "no-void-for-insert")
        val notRead = whyNotChanged("SKIPPED", "provider-rejects-r")
        assertEquals(noRoom, whyJobFailed(listOf(noRoom)))
        assertEquals("None of the files could be changed. $noRoom", whyJobFailed(listOf(noRoom, noRoom)))
        assertEquals("None of the files could be changed.", whyJobFailed(listOf(noRoom, notRead)))
    }

    @Test
    fun `no code of the engine reaches the screen`() {
        val codes = listOf(
            "SKIPPED" to "provider-rejects-r", "SKIPPED" to "not-mkv", "SKIPPED" to "parse-error: Segment element not found",
            "SKIPPED" to "unknown-skip", "SKIPPED" to "signature-read-error: null", "SKIPPED" to "canceled",
            "SKIPPED" to "non-regular/non-seekable/read-only/provider-rejects-rw", "SKIPPED" to "content-signature-mismatch",
            "SKIPPED" to "multi-byte FlagDefault not supported", "SKIPPED" to "unsafe-edit-plan",
            "SKIPPED" to "chosen-track-not-found", "SKIPPED" to "webm-write-not-supported-in-a0",
            "FAILED" to "write-exception: EIO", "FAILED" to "write-error-rolled-back: EIO", "PENDING" to "",
            "PARTIAL" to "verification-failed-rollback-error: EIO"
        )
        for ((status, reason) in codes) {
            val words = whyNotChanged(status, reason)
            assertTrue(words, words.endsWith("."))
            assertFalse(words, reason.isNotEmpty() && reason in words)
        }
        assertEquals("The file could not be read.", rowNote("SKIPPED", "analyze-failed: EBML"))
        assertEquals("", rowNote("SKIPPED", "not-mkv"))
        assertEquals("multiple tel audio tracks", rowNote("SKIPPED", "multiple tel audio tracks"))
    }
}

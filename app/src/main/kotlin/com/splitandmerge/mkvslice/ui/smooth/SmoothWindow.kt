package com.splitandmerge.mkvslice.ui.smooth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.domain.merger.MergeFormatters
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType

/** What the small window over other apps shows. */
data class SmoothWindowState(
    val headline: String,
    val name: String = "",
    /** Null when nothing runs. */
    val pct: Int? = null,
    val note: String = ""
)

/**
 * Whether the app should stay on the screen in a small window when the user opens another app. Android gives an app
 * without a window only the slow cores after some minutes, which makes re-encoding up to three times slower.
 */
internal fun wantsSmallWindow(jobs: List<JobEntity>): Boolean =
    jobs.any { it.type == JobType.SMOOTH && it.status == JobStatus.RUNNING }

internal fun smoothWindowState(jobs: List<JobEntity>): SmoothWindowState {
    val smooth = jobs.filter { it.type == JobType.SMOOTH }
    val waiting = smooth.count { it.status == JobStatus.QUEUED }
    val running = smooth.firstOrNull { it.status == JobStatus.RUNNING }
    if (running != null) {
        val pct = running.progressPct.coerceIn(0, 100)
        val left = running.etaSeconds?.takeIf { it > 0 }?.let { "${MergeFormatters.formatEta(it.toLong())} left" }
        val more = if (waiting > 0) "$waiting more waiting" else null
        return SmoothWindowState("$pct%", running.outputBaseName, pct, listOfNotNull(left, more).joinToString(" · "))
    }
    if (waiting > 0) return SmoothWindowState("Next video…")
    val last = smooth.maxByOrNull { it.updatedAt }
    val headline = when (last?.status) {
        JobStatus.FAILED -> "Failed"
        JobStatus.CANCELLED -> "Cancelled"
        else -> "Done"
    }
    // Android keeps the first tap for itself and shows its own buttons, so one tap can't open the app
    return SmoothWindowState(headline, last?.outputBaseName.orEmpty(), note = "Tap, then the arrows, to open")
}

@Composable
fun SmoothWindow(state: SmoothWindowState) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(12.dp)
    ) {
        Text(state.headline, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
        state.pct?.let { LinearProgressIndicator(progress = { it / 100f }, modifier = Modifier.fillMaxWidth()) }
        if (state.name.isNotEmpty()) {
            Text(state.name, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
        }
        if (state.note.isNotEmpty()) {
            Text(state.note, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

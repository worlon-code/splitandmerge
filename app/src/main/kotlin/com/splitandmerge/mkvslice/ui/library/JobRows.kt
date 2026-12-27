package com.splitandmerge.mkvslice.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ProgressLine
import com.splitandmerge.mkvslice.ui.components.PulseDot
import com.splitandmerge.mkvslice.ui.components.RowDivider
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.ui.components.shimmer

@Composable
private fun JobWords(job: Job, now: Long) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LeadIcon(iconOf(job.type), description = job.type.word)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                job.outputBaseName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                jobLine(job, jobTime(job.createdAt, now)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (job.status == JobStatus.RUNNING) PulseDot()
        JobTag(job)
    }
}

/** A job that runs or waits, as a card with its progress. */
@Composable
internal fun ActiveJobCard(job: Job, isSelected: Boolean, now: Long, onClick: () -> Unit) {
    AppCard(
        tone = if (isSelected) Tone.CHOSEN else Tone.PLAIN,
        onClick = onClick,
        spacing = 10,
        modifier = Modifier.padding(bottom = 8.dp)
    ) {
        JobWords(job, now)
        if (job.status == JobStatus.RUNNING) ProgressLine(job.progress)
    }
}

/** A job of the past, as a row of a list. */
@Composable
internal fun JobItemRow(job: Job, isSelected: Boolean, now: Long, onClick: () -> Unit) {
    val shape: Shape = MaterialTheme.shapes.medium
    Column {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                .clickable(onClick = onClick)
                .heightIn(min = 60.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            JobWords(job, now)
        }
        RowDivider()
    }
}

/** Stands for a job while the list is loading. */
@Composable
internal fun ShimmerJobRow() {
    @Composable
    fun Block(modifier: Modifier) =
        Box(modifier.clip(MaterialTheme.shapes.extraSmall).background(MaterialTheme.colorScheme.surfaceVariant).shimmer())
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
    ) {
        Block(Modifier.size(36.dp))
        Column(modifier = Modifier.weight(1f)) {
            Block(Modifier.fillMaxWidth(0.6f).height(14.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Block(Modifier.fillMaxWidth(0.35f).height(12.dp))
        }
        Block(Modifier.size(width = 52.dp, height = 24.dp))
    }
}

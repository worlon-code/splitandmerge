package com.splitandmerge.mkvslice.ui.filedetails

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.LoadingArc
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.Note
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.RowDivider
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.Tag
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.util.format.formatFileSize

/** Everything that is in a video. Opened from the Split page. */
@Composable
fun FileDetailsScreen(viewModel: FileDetailsViewModel, onBack: () -> Unit, onSplit: () -> Unit) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = { AppTopBar("Video details", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        PageWithButton(
            modifier = Modifier.padding(padding),
            button = {
                MainButton(
                    "Split this video",
                    onSplit,
                    icon = Icons.AutoMirrored.Filled.CallSplit,
                    enabled = state.details != null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        ) {
            val details = state.details
            when {
                state.isLoading -> ReadingVideo()
                details != null -> Details(details)
                else -> CantBeRead(state.error, onRetry = { viewModel.probeFile(state.uri, state.filename) })
            }
        }
    }
}

@Composable
fun ReadingVideo() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp)
    ) {
        LoadingArc(modifier = Modifier.size(44.dp))
        Text("Reading the video…", style = MaterialTheme.typography.titleMedium)
        Text(
            "Large files take a few seconds.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** A video that can't be read, with what is known about why. */
@Composable
fun CantBeRead(reason: String?, onRetry: () -> Unit, onPickAnother: (() -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Note("The file may be damaged or still copying.", title = "This video can't be read", tone = Tone.ERROR)
        if (!reason.isNullOrBlank()) {
            Text(reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MainButton("Try again", onRetry)
            if (onPickAnother != null) SideButton("Pick another video", onPickAnother)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Details(file: FileDetails) {
    AppCard(tone = Tone.MAIN, spacing = 10) {
        Text(file.name, style = MaterialTheme.typography.titleMedium)
        val facts = listOf(
            if (file.sizeBytes > 0) formatFileSize(file.sizeBytes) else "Unknown size",
            if (file.durationSec > 0) clock(file.durationSec) else "Unknown length",
            if (file.resolution == "Unknown") "Unknown picture size" else file.resolution.replace("x", " × "),
            containerWord(file.container, file.name)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            facts.forEach { Tag(it, Tone.PLAIN) }
        }
    }
    Tracks("Video", file.streams.filter { it.type == "Video" }, isCounted = false)
    Tracks("Audio", file.streams.filter { it.type == "Audio" })
    Tracks("Subtitles", file.streams.filter { it.type == "Subtitle" })
    // Covers, fonts and data go into the parts too
    Tracks("Also in the file", file.streams.filter { it.type !in listOf("Video", "Audio", "Subtitle") })
}

@Composable
private fun Tracks(title: String, tracks: List<MediaStream>, isCounted: Boolean = true) {
    if (tracks.isEmpty()) return
    SectionTitle(if (isCounted) "$title · ${tracks.size}" else title)
    AppCard(padding = PaddingValues(horizontal = 14.dp, vertical = 4.dp), spacing = 0) {
        tracks.forEachIndexed { i, track ->
            if (i > 0) RowDivider()
            ListRow(
                title = track.name,
                subtitle = track.details,
                lead = if (track.type == "Video") ({ LeadIcon(Icons.Default.Videocam) }) else null,
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (track.isForced) Tag("Forced")
                        if (track.isDefault && track.type != "Video") Tag("Default", Tone.MAIN)
                    }
                }
            )
        }
    }
}

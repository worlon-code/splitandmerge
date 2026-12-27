package com.splitandmerge.mkvslice.ui.splitconfig

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.tracks.TrackOption
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.RowAction

/** Says which tracks the parts get. A tap opens the list. */
@Composable
internal fun TracksCard(state: SplitConfigState, onOpen: () -> Unit) {
    AppCard(onClick = onOpen, padding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
        ListRow(
            title = "Audio and subtitles",
            subtitle = keptTracksText(state.tracks, state.leftOut),
            lead = { LeadIcon(Icons.Default.Subtitles) },
            trailing = { RowAction("Choose") }
        )
        if (state.nothingLeft) KeepOne()
    }
}

@Composable
private fun KeepOne() {
    Text("Keep at least one track.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

/** The audio and subtitle tracks of the video, to choose which ones the parts get. */
@Composable
internal fun TrackList(
    state: SplitConfigState,
    onKeep: (index: Int, keep: Boolean) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Tracks to keep", style = MaterialTheme.typography.titleLarge)
        Text(
            "A track without a tick is left out of the parts. Your original video stays as it is.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // A film can have dozens of subtitles
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
        ) {
            state.tracks.forEach { track -> TrackRow(track, isKept = track.index !in state.leftOut) { onKeep(track.index, it) } }
        }
        Text(keptTracksText(state.tracks, state.leftOut), style = MaterialTheme.typography.bodyMedium)
        if (state.nothingLeft) KeepOne()
        MainButton("Done", onDone, Modifier.fillMaxWidth())
    }
}

@Composable
private fun TrackRow(track: TrackOption, isKept: Boolean, onKeep: (Boolean) -> Unit) {
    AppCard(padding = PaddingValues(0.dp)) {
        // The whole row is the switch
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = isKept, role = Role.Checkbox, onValueChange = onKeep)
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Checkbox(checked = isKept, onCheckedChange = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(track.name, style = MaterialTheme.typography.bodyMedium)
                Text(
                    (if (track.isAudio) "Audio" else "Subtitle") + ", " + track.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** "All tracks are kept", or "Kept: 1 of 2 audio, 0 of 3 subtitles". */
internal fun keptTracksText(tracks: List<TrackOption>, leftOut: Set<Int>): String {
    if (tracks.none { it.index in leftOut }) return "All tracks are kept"
    return "Kept: " + listOf(true to "audio", false to "subtitles").mapNotNull { (isAudio, name) ->
        val all = tracks.filter { it.isAudio == isAudio }
        if (all.isEmpty()) null else "${all.count { it.index !in leftOut }} of ${all.size} $name"
    }.joinToString(", ")
}

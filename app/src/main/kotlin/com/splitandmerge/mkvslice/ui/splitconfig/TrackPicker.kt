package com.splitandmerge.mkvslice.ui.splitconfig

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splitandmerge.mkvslice.domain.tracks.TrackOption

/** The audio and subtitle tracks of the video, to choose which ones the parts get. */
@Composable
fun TrackPicker(
    tracks: List<TrackOption>,
    leftOut: Set<Int>,
    nothingLeft: Boolean,
    onKeep: (index: Int, keep: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tracks.isEmpty()) return
    // A film can have dozens of subtitles, so the list opens only when it is wanted
    var open by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Audio and Subtitles", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    text = keptTracksText(tracks, leftOut),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = { open = !open }) {
                Text(if (open) "Close" else "Choose")
            }
        }
        if (nothingLeft) {
            Text(
                text = "Keep at least one track.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (open) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                tracks.forEach { track ->
                    val kept = track.index !in leftOut
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = kept, role = Role.Checkbox) { onKeep(track.index, it) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        // The whole row is the switch
                        Checkbox(checked = kept, onCheckedChange = null)
                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(track.name, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = (if (track.isAudio) "Audio" else "Subtitle") + ", " + track.details,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Text(
                text = "A track without a tick is left out of the parts. Your original video stays as it is.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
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

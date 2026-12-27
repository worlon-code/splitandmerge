package com.splitandmerge.mkvslice.ui.smooth

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.Tag
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook

/** One video: whether it is chosen, how far apart its jumps are, and whether it needs a new copy. */
@Composable
internal fun VideoRow(video: VideoToSmooth, onChoose: (Boolean) -> Unit, onRemove: () -> Unit) {
    val canChoose = video.need == SmoothNeed.NEEDED || video.need == SmoothNeed.SMOOTH
    AppCard(padding = PaddingValues(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .toggleable(video.isChosen, enabled = canChoose, role = Role.Checkbox, onValueChange = onChoose)
                    .padding(vertical = 6.dp)
            ) {
                if (canChoose) Checkbox(checked = video.isChosen, onCheckedChange = null)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.filename,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = videoText(video),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (video.need == SmoothNeed.IMPOSSIBLE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                when (video.need) {
                    SmoothNeed.NEEDED -> Tag("Needs it", Tone.WARNING)
                    SmoothNeed.SMOOTH -> Tag("Already smooth", Tone.CHOSEN)
                    SmoothNeed.IMPOSSIBLE -> Tag("Left out", Tone.ERROR)
                    SmoothNeed.UNKNOWN -> Unit
                }
            }
            IconButton(onClick = onRemove) { Icon(Icons.Default.Close, contentDescription = "Remove ${video.filename}") }
        }
        if (LocalAppLook.current == AppLook.BLOCKS && canChoose) {
            JumpMarks(video.gapSeconds, now = "Now", modifier = Modifier.padding(end = 10.dp, bottom = 6.dp))
        }
    }
}

/** One minute of a video, with a mark at every place a player can jump to: as it is, and in the new copy. */
@Composable
internal fun JumpMarks(gapSeconds: Double, now: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(now, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Marks(gapSeconds)
        Text("After", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // The new copy has one a second. Drawn every two, the marks can still be told apart.
        Marks(2.0)
    }
}

@Composable
private fun Marks(gapSeconds: Double) {
    val line = MaterialTheme.colorScheme.outline
    val mark = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(12.dp)) {
        val thick = 1.5.dp.toPx()
        val width = size.width - thick
        drawLine(line, Offset(0f, size.height - thick / 2), Offset(size.width, size.height - thick / 2), 1.dp.toPx())
        for (second in jumpPlaces(gapSeconds)) {
            val x = (width * second / 60).toFloat() + thick / 2
            drawLine(mark, Offset(x, 0f), Offset(x, size.height), thick)
        }
    }
}

/** The seconds of one minute that a player can jump to. */
internal fun jumpPlaces(gapSeconds: Double): List<Double> =
    generateSequence(0.0) { it + gapSeconds.coerceAtLeast(1.0) }.takeWhile { it <= 60.0 }.toList()

package com.splitandmerge.mkvslice.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A row of the second look: flat, with a bar at its start and a line below it. */
@Composable
fun BarRow(
    modifier: Modifier = Modifier,
    isOpen: Boolean = false,
    barColor: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    Column(modifier.background(if (isOpen) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
                .padding(vertical = 6.dp)
                // Drawn, because measuring a row for its bar leaves gaps when words wrap
                .drawBehind { drawRect(barColor, size = Size(3.dp.toPx(), size.height)) }
                .padding(start = 15.dp)
                .heightIn(min = 44.dp)
        ) {
            content()
        }
        RowDivider()
    }
}

/** One of several things of which exactly one is chosen. */
@Composable
fun ChoiceRow(title: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, subtitle: String? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            if (!subtitle.isNullOrEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        RadioButton(selected = selected, onClick = null)
    }
}

/** The big ring of the first look. Without a [percent] it only turns. */
@Composable
fun PercentRing(percent: Int?, progress: Float = (percent ?: 0) / 100f, below: @Composable ColumnScope.() -> Unit = {}) {
    val size = Modifier.size(204.dp)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(contentAlignment = Alignment.Center) {
        if (percent == null) {
            CircularProgressIndicator(modifier = size, strokeWidth = 14.dp, trackColor = track, strokeCap = StrokeCap.Butt)
            Text("…", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        } else {
            CircularProgressIndicator(progress = { progress }, modifier = size, strokeWidth = 14.dp, trackColor = track, strokeCap = StrokeCap.Butt)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$percent%", fontSize = 42.sp, fontWeight = FontWeight.Bold)
                below()
            }
        }
    }
}

/** The ring with what is being done under it, and the [file] it is at. */
@Composable
fun RingWords(percent: Int?, title: String, text: String, file: String = "") {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp)
    ) {
        PercentRing(percent)
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
        if (file.isNotEmpty()) {
            Text(
                file,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

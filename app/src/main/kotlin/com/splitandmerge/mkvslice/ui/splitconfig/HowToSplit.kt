package com.splitandmerge.mkvslice.ui.splitconfig

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.PartsStepper
import com.splitandmerge.mkvslice.ui.components.SPLIT_PARTS
import com.splitandmerge.mkvslice.ui.components.Segments
import com.splitandmerge.mkvslice.ui.components.SizeField
import com.splitandmerge.mkvslice.ui.components.SwitchRow
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.ui.filedetails.clock

@Composable
internal fun ByNumberOrSize(isByNumber: Boolean, onChange: (Boolean) -> Unit) {
    Segments(listOf("By number", "By size"), selected = if (isByNumber) 0 else 1, onSelect = { onChange(it == 0) })
}

/** The choices of a normal split. The same for one video and for several. */
@Composable
internal fun HowToSplit(
    isByNumber: Boolean,
    onByNumber: (Boolean) -> Unit,
    parts: Int,
    onParts: (Int) -> Unit,
    alsoUnderCap: Boolean,
    onAlsoUnderCap: (Boolean) -> Unit,
    sizeGb: Float,
    onSize: (Float) -> Unit
) {
    ByNumberOrSize(isByNumber, onByNumber)
    if (isByNumber) {
        PartsStepper(parts, SPLIT_PARTS, onParts)
        AppCard {
            SwitchRow(
                title = "Also keep each part under",
                hint = "For drives or apps with a file limit. It can make more parts.",
                checked = alsoUnderCap,
                onChange = onAlsoUnderCap
            )
            if (alsoUnderCap) LargestPart(sizeGb, onSize)
        }
    } else {
        LargestPart(sizeGb, onSize)
    }
}

@Composable
private fun LargestPart(sizeGb: Float, onSize: (Float) -> Unit) {
    SizeField(
        sizeGb = sizeGb,
        onSizeChange = { onSize(it ?: 0f) },
        label = "Largest part (GB)",
        modifier = Modifier.fillMaxWidth()
    )
}

/** What will come out, with a block for each part. */
@Composable
internal fun SplitPreview(state: SplitConfigState) {
    val parts = state.predictedPartCount
    AppCard(tone = Tone.MAIN, spacing = 8) {
        Text(splitTitle(parts, state.predictedPartSizeGb, state.isPartCountAGuess), style = MaterialTheme.typography.titleMedium)
        if (parts > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                partNumbers(parts).forEach { number ->
                    // With a few parts there is room for their length
                    val length = if (parts in 2..4 && !state.isByteSplit && state.fileDurationSec > 0) " · ${clock(state.fileDurationSec / parts)}" else ""
                    PartBlock(if (number == null) "…" else "$number$length", Modifier.weight(1f))
                }
            }
        }
        Text(splitHint(parts, state.isByteSplit), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PartBlock(text: String, modifier: Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.primary)
            .padding(vertical = 6.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary, maxLines = 1)
    }
}

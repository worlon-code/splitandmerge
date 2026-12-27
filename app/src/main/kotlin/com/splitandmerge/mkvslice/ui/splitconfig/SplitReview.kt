package com.splitandmerge.mkvslice.ui.splitconfig

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.ui.components.AppSheet
import com.splitandmerge.mkvslice.ui.components.FactRow
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.rememberFolderName
import com.splitandmerge.mkvslice.util.format.formatSizeGb
import com.splitandmerge.mkvslice.util.format.sizeInputText

/** Every choice once more, before the split starts. */
@Composable
internal fun SplitReviewSheet(state: SplitConfigState, onDismiss: () -> Unit, onStart: () -> Unit) {
    AppSheet(onDismiss) { SplitReview(state, onDismiss, onStart) }
}

@Composable
internal fun SplitReview(state: SplitConfigState, onBack: () -> Unit, onStart: () -> Unit) {
    val folder = rememberFolderName(state.outputFolder)
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp)
    ) {
        Text("Ready to split", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 4.dp))
        reviewRows(state).forEach { (name, value) -> FactRow(name, value) }
        FactRow("Save to", folder)
        Text(
            if (state.isByteSplit) {
                "The parts can't be played on their own. Merge them all with this app to get back an exact copy of the original file."
            } else {
                "Cuts are made at the nearest keyframe, so the times can differ slightly. The quality stays the same."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SideButton("Back", onBack, Modifier.weight(1f))
            MainButton("Start", onStart, Modifier.weight(1f), icon = Icons.AutoMirrored.Filled.CallSplit)
        }
    }
}

/** The chosen values by name, without the folder. */
internal fun reviewRows(state: SplitConfigState): List<Pair<String, String>> {
    val size = if (state.isByteSplit) {
        "${state.byteSizeCapInput.trim()} ${state.byteSplitSizeUnit.name}"
    } else {
        "${sizeInputText(state.sizeCapGb)} GB"
    }
    val how = when (state.mode) {
        SplitMode.EXACT_PARTS -> "Into ${state.partsCount} parts"
        SplitMode.SIZE_CAP_ONLY -> "By size, at most $size each"
        SplitMode.BOTH -> "Into ${state.partsCount} parts or more, at most $size each"
    }
    val tracks = listOf("Audio" to true, "Subtitles" to false).mapNotNull { (name, isAudio) ->
        val all = state.tracks.filter { it.isAudio == isAudio }
        val kept = all.count { it.index !in state.leftOut }
        when {
            all.isEmpty() -> null
            state.isByteSplit || kept == all.size -> name to if (all.size == 1) "Kept" else "All ${all.size} kept"
            else -> name to "$kept of ${all.size} kept"
        }
    }
    return listOf("Name" to state.baseName) +
        listOfNotNull(("Kind" to "Exact byte copy").takeIf { state.isByteSplit }) +
        listOf(
            "How" to how,
            "Result" to filesText(state.predictedPartCount, state.isPartCountAGuess),
            "Each part" to "About ${formatSizeGb(state.predictedPartSizeGb)}"
        ) + tracks
}

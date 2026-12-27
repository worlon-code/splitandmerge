package com.splitandmerge.mkvslice.ui.mergeorder

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.EmptyState
import com.splitandmerge.mkvslice.ui.components.LoadingArc
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.Note
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.PieceBlocks
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.components.StatsCard
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.ui.filedetails.clock
import com.splitandmerge.mkvslice.ui.progress.PieceState
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.util.format.formatFileSize

/** The parts to merge, in their order. A tablet in the first look has what they add up to on the right. */
@Composable
fun MergeOrderScreen(
    viewModel: MergeOrderViewModel,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    isTablet: Boolean = false
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        for (uri in uris) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: SecurityException) {
                // It can still be read until the app closes
            }
        }
        if (uris.isNotEmpty()) viewModel.addParts(uris.map { it.toString() })
    }
    val addParts = { filePicker.launch(arrayOf("video/x-matroska", "video/mp4", "video/*", "application/json")) }

    val isBlocks = LocalAppLook.current == AppLook.BLOCKS
    val isEmpty = state.parts.isEmpty()
    val canContinue = !state.verifying && !state.checking && state.isCompatible && !isEmpty

    val list: @Composable () -> Unit = {
        state.notice?.let { Note(it, tone = Tone.STRONG) }
        state.error?.let { Note(it, title = "These files weren't added", tone = Tone.ERROR) }
        if (isEmpty) {
            if (!state.verifying) {
                EmptyState(
                    icon = Icons.AutoMirrored.Filled.MergeType,
                    title = "No parts yet",
                    text = "Add the parts of one video. They are put in the order of their numbers."
                )
            }
        } else {
            val canSort = !state.isByteMerge && state.parts.size > 1
            if (!state.isByteMerge) {
                SectionTitle(if (canSort) "Parts · drag to reorder" else "Parts") {
                    if (canSort) QuietButton("Sort by name", viewModel::sortByName)
                }
            }
            PartRows(state.parts, isOrderFixed = state.isByteMerge && state.isCompatible, viewModel::reorderParts, viewModel::removePart)
        }
        if (state.verifying) Checking("Adding the parts…")
    }
    val sum: @Composable () -> Unit = { if (!isEmpty) PartsSummary(state) }
    val add: @Composable (Modifier) -> Unit = {
        if (isEmpty) {
            MainButton("Add parts", addParts, it, Icons.Default.Add, enabled = !state.verifying)
        } else {
            SideButton("Add parts", addParts, it, Icons.Default.Add, enabled = !state.verifying)
        }
    }
    val next: @Composable (Modifier) -> Unit = {
        MainButton("Next", onContinue, it, Icons.AutoMirrored.Filled.KeyboardArrowRight, enabled = canContinue)
    }

    Scaffold(
        topBar = { AppTopBar("Merge parts", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        when {
            isTablet && !isBlocks -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(padding).fillMaxSize()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, bottom = 16.dp)
                ) { list() }
                SidePane(Modifier.weight(1f)) {
                    PageWithButton(margin = 0.dp, button = { next(Modifier.fillMaxWidth()) }) {
                        sum()
                        add(Modifier.fillMaxWidth())
                    }
                }
            }
            else -> PageWithButton(
                Modifier.padding(padding),
                button = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        add(Modifier.weight(1f))
                        next(Modifier.weight(1f))
                    }
                }
            ) {
                if (isBlocks) sum()
                list()
                if (!isBlocks) sum()
            }
        }
    }
}

/** What the parts add up to, and whether they fit together. */
@Composable
private fun PartsSummary(state: MergeOrderState) {
    val isExact = state.isByteMerge
    if (!state.isCompatible && !state.checking) {
        Note(
            text = listOfNotNull(
                state.compatibilityError ?: "They have a different codec or picture size.",
                "Remove it to continue.".takeIf { state.parts.any { part -> part.errorDetails != null } }
            ).joinToString("\n"),
            title = problemTitle(state.compatibilityError, isExact),
            tone = Tone.ERROR
        )
    }
    val fits = when {
        state.checking -> null
        !state.isCompatible -> ""
        isExact -> "Exact-byte parts: all ${state.parts.size} are here and belong together."
        state.parts.size == 1 -> "Add the other parts too."
        else -> "Same codec and tracks: ready to join."
    }
    val blocks: @Composable () -> Unit = {
        PieceBlocks(
            blocks = state.parts.mapIndexed { index, part -> "${index + 1}" to if (part.errorDetails == null) PieceState.DONE else PieceState.FAILED },
            weights = state.parts.map { it.sizeBytes.toFloat() }
        )
        if (fits == null) Checking("Checking the parts…") else if (fits.isNotEmpty()) Text(fits, style = MaterialTheme.typography.bodySmall)
    }
    if (LocalAppLook.current == AppLook.BLOCKS) {
        StatsCard(
            listOfNotNull(
                "${state.parts.size}" to if (state.parts.size == 1) "part" else "parts",
                lengthOf(state.parts)?.let { clock(it) to "length" },
                formatFileSize(state.parts.sumOf { it.sizeBytes }) to "size"
            )
        ) { blocks() }
    } else {
        AppCard(tone = Tone.CHOSEN, spacing = 10) {
            Text(totalText(state.parts), style = MaterialTheme.typography.titleSmall)
            blocks()
        }
    }
}

@Composable
private fun Checking(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LoadingArc(modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

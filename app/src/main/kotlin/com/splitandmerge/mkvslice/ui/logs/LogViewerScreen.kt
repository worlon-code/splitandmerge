package com.splitandmerge.mkvslice.ui.logs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.EmptyState
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.Note
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.util.format.formatFileSize

/** What the app wrote down in the last days, to look at and to share when something went wrong. */
@Composable
fun LogViewerScreen(viewModel: LogViewerViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600

    LaunchedEffect(viewModel) { viewModel.shareEvents.collect { context.startActivity(it) } }

    if (state.showClearConfirm) {
        AlertDialog(
            onDismissRequest = { viewModel.setShowClearConfirm(false) },
            title = { Text("Clear all logs?") },
            text = { Text("The logs are deleted for good. Today's log stays, but is emptied.") },
            confirmButton = { TextButton(onClick = viewModel::clearAllLogs) { Text("Clear all") } },
            dismissButton = { TextButton(onClick = { viewModel.setShowClearConfirm(false) }) { Text("Cancel") } }
        )
    }

    Scaffold(
        topBar = {
            AppTopBar("Logs", onBack = onBack, actions = {
                IconButton(onClick = { state.selectedFile?.let { viewModel.share(it.name) } }, enabled = state.selectedFile != null) {
                    Icon(Icons.Default.Share, contentDescription = "Share log")
                }
                ClearMenu { viewModel.setShowClearConfirm(true) }
            })
        }
    ) { padding ->
        val page = Modifier.fillMaxSize().padding(padding)
        when {
            state.files.isEmpty() -> if (!state.isLoading) {
                EmptyState(
                    Icons.AutoMirrored.Filled.List,
                    "No logs yet",
                    "Written when jobs run or something goes wrong. $KEPT_TEXT",
                    Modifier.padding(padding)
                )
            }
            LocalAppLook.current == AppLook.BLOCKS -> Box(page, contentAlignment = Alignment.TopCenter) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.widthIn(max = 720.dp).padding(horizontal = 16.dp).padding(bottom = 12.dp)
                ) {
                    FileChips(state, viewModel::selectFile)
                    Lines(state, viewModel::loadFull, Modifier.weight(1f))
                    KeptText()
                }
            }
            isTablet -> Row(page) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(0.3f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
                ) {
                    FileList(state, viewModel::selectFile)
                    KeptText()
                }
                SidePane(modifier = Modifier.weight(0.7f)) { Lines(state, viewModel::loadFull, Modifier.weight(1f)) }
            }
            else -> Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = page.padding(horizontal = 16.dp).padding(bottom = 12.dp)
            ) {
                // Two and a half rows, so that it shows when there are more
                Box(Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState())) { FileList(state, viewModel::selectFile) }
                Lines(state, viewModel::loadFull, Modifier.weight(1f))
                KeptText()
            }
        }
    }
}

@Composable
private fun ClearMenu(onClear: () -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = "More") }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuItem(text = { Text("Clear all logs") }, onClick = {
                isOpen = false
                onClear()
            })
        }
    }
}

@Composable
private fun KeptText() =
    Text(KEPT_TEXT, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun FileList(state: LogViewerState, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        state.files.forEach { file ->
            val isSelected = file.name == state.selectedFile?.name
            AppCard(
                tone = if (isSelected) Tone.CHOSEN else Tone.PLAIN,
                onClick = { onSelect(file.name) },
                padding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.semantics { selected = isSelected }
            ) {
                ListRow(
                    dayText(file, state.files),
                    subtitle = formatFileSize(file.sizeBytes),
                    trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) }
                )
            }
        }
    }
}

@Composable
private fun FileChips(state: LogViewerState, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        state.files.forEach { file ->
            FilterChip(
                selected = file.name == state.selectedFile?.name,
                onClick = { onSelect(file.name) },
                label = { Text("${dayText(file, state.files)} · ${formatFileSize(file.sizeBytes)}") }
            )
        }
    }
}

/** The lines of the open file, from its newest end. They can be selected and copied. */
@Composable
private fun Lines(state: LogViewerState, onLoadAll: () -> Unit, modifier: Modifier) {
    val file = state.selectedFile
    if (file == null) {
        Text("Choose a log to see its lines.", style = MaterialTheme.typography.bodyMedium, modifier = modifier)
        return
    }
    val list = rememberLazyListState()
    LaunchedEffect(state.lines) { if (state.lines.isNotEmpty()) list.scrollToItem(state.lines.size - 1) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        if (state.truncated) {
            Note("", title = "Showing the last 500 KB", tone = Tone.STRONG)
            SideButton("Load all (${formatFileSize(file.sizeBytes)})", onLoadAll)
        }
        AppCard(modifier = Modifier.weight(1f, fill = false)) {
            SelectionContainer {
                LazyColumn(state = list) {
                    items(state.lines) { line -> Line(line) }
                }
            }
        }
    }
}

@Composable
private fun Line(line: LogLine) {
    val (time, text) = splitTime(line.text)
    val style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(line.lineNumber.toString(), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(min = 26.dp))
        Text(
            buildAnnotatedString {
                if (time.isNotEmpty()) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$time ") }
                append(text)
            },
            style = style,
            modifier = Modifier.weight(1f)
        )
    }
}

private const val KEPT_TEXT = "Kept 7 days on this device, never sent."

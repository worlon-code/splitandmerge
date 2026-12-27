package com.splitandmerge.mkvslice.ui.defaulttracks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.BarRow
import com.splitandmerge.mkvslice.ui.components.EmptyState
import com.splitandmerge.mkvslice.ui.components.ListWithButton
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.NoticeBar
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.components.Tag
import com.splitandmerge.mkvslice.ui.components.Tone

private const val HOW_SIMILAR_WORKS =
    "Similar files get the same language, or else the same track number. A language with a region, like en-US, " +
        "doesn't match files without one. Check the tracks of each file before you apply."

/** The files that were found, and the editor of one of them: beside the list on a tablet, in its place on a phone. */
@Composable
internal fun ReadyPage(
    viewModel: DefaultTracksViewModel,
    files: List<FileRowState>,
    editedFile: FileRowState?,
    drafts: Map<String, TrackDraft>,
    isTablet: Boolean
) {
    val editor: @Composable (Dp) -> Unit = { margin ->
        if (editedFile == null) {
            EmptyState(Icons.Default.EditNote, "No file is open", "Tap a file to choose its audio and subtitles.")
        } else {
            key(editedFile.uri) { FileEditor(viewModel, editedFile, drafts[editedFile.uri], files.count { it.isMkv } > 1, margin) }
        }
    }
    when {
        files.none { it.isMkv } -> NoFiles(viewModel, files)
        !isTablet -> if (editedFile != null) editor(16.dp) else FileListBatchScreen(viewModel, files)
        else -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxSize()) {
            val list: @Composable (Dp) -> Unit = { FileListBatchScreen(viewModel, files, openUri = editedFile?.uri, margin = it) }
            if (LocalAppLook.current == AppLook.BLOCKS) {
                Box(Modifier.weight(1f).fillMaxHeight()) { editor(16.dp) }
                SidePane(Modifier.weight(1f)) { list(0.dp) }
            } else {
                Box(Modifier.weight(1f).fillMaxHeight()) { list(16.dp) }
                SidePane(Modifier.weight(1f)) { editor(0.dp) }
            }
        }
    }
}

@Composable
private fun NoFiles(viewModel: DefaultTracksViewModel, files: List<FileRowState>) {
    val text = if (files.size == 1) "${files.first().displayName} is not an MKV file." else "Only MKV files can be changed."
    Column {
        viewModel.scanNotice?.let { NoticeBar(it) }
        EmptyState(Icons.Default.FolderOff, "No MKV files here", text) {
            MainButton("Pick something else", viewModel::cancelToPicker)
        }
    }
}

@Composable
fun FileListBatchScreen(
    viewModel: DefaultTracksViewModel,
    filesList: List<FileRowState>,
    modifier: Modifier = Modifier,
    openUri: String? = null,
    margin: Dp = 16.dp
) {
    val lastEditedUri by viewModel.lastEditedUri.collectAsState()
    val hint by viewModel.applyHint.collectAsState()
    val chosen = filesList.count { it.isChecked && it.isMkv }
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS

    ListWithButton(
        modifier = modifier,
        margin = margin,
        spacing = if (isBlocks) 0.dp else 8.dp,
        button = { ListButtons(viewModel, lastEditedUri, hint, chosen, filesList.count { it.isMkv } > 1) }
    ) {
        viewModel.scanNotice?.let { notice -> item { NoticeBar(notice) } }
        item {
            SectionTitle(filesWord(filesList.count { it.isMkv })) {
                Row {
                    QuietButton("Select all", viewModel::selectAll)
                    QuietButton("Select none", viewModel::selectNone)
                }
            }
        }
        items(filesList) { file ->
            FileRowItem(
                file = file,
                onToggle = { viewModel.toggleCheck(file.uri) },
                onClick = { if (file.canBeChanged) viewModel.openEditor(file.uri) },
                isOpen = file.uri == openUri
            )
        }
    }
}

@Composable
private fun ColumnScope.ListButtons(viewModel: DefaultTracksViewModel, lastEditedUri: String?, hint: String?, chosen: Int, hasOthers: Boolean) {
    if (hasOthers) {
        SideButton(
            "Use for similar files",
            onClick = { lastEditedUri?.let(viewModel::applyToSimilar) },
            icon = Icons.Default.Check,
            enabled = lastEditedUri != null,
            modifier = Modifier.fillMaxWidth()
        )
        if (hint != null) {
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(
            if (lastEditedUri == null) "Tap a file to choose its tracks. Then you can use them for similar files." else HOW_SIMILAR_WORKS,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
    }
    MainButton(
        if (chosen == 0) "Apply" else "Apply to ${filesWord(chosen)}",
        onClick = viewModel::applyChanges,
        enabled = chosen > 0,
        modifier = Modifier.fillMaxWidth()
    )
}

/** A file of the list: a tick, its name, what will play first and what happens to it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FileRowItem(file: FileRowState, onToggle: () -> Unit, onClick: () -> Unit, isOpen: Boolean = false) {
    val audio = audioWord(file)
    val subtitles = subtitleWord(file)
    val (state, tone) = stateOf(file)
    val open = onClick.takeIf { file.canBeChanged }
    val tick: @Composable () -> Unit = { Checkbox(checked = file.isChecked, onCheckedChange = { onToggle() }, enabled = file.canBeChanged) }
    val name: @Composable () -> Unit = {
        Text(
            file.displayName,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
    val notes: @Composable () -> Unit = {
        val problem = rowNote(file.status, file.reason)
        if (problem.isNotEmpty()) Text(problem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        file.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }

    if (LocalAppLook.current == AppLook.BLOCKS) {
        BarRow(isOpen = isOpen, onClick = open) {
            tick()
            Column(modifier = Modifier.weight(1f)) {
                name()
                val tracks = listOfNotNull(audio?.let { "Audio $it" }, subtitles?.let { "Subs $it" }).joinToString(" · ")
                if (tracks.isNotEmpty()) {
                    Text(tracks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                notes()
            }
            Tag(state, tone)
        }
    } else {
        AppCard(
            tone = if (isOpen) Tone.CHOSEN else Tone.PLAIN,
            onClick = open,
            padding = PaddingValues(start = 2.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tick()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    name()
                    if (audio != null || subtitles != null) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            audio?.let { Tag("Audio: $it") }
                            subtitles?.let { Tag("Subs: $it") }
                        }
                    }
                    notes()
                }
                Tag(state, tone)
            }
        }
    }
}

package com.splitandmerge.mkvslice.ui.rename

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.db.entity.CleanupPatternEntity
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppSheet
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.components.SwitchRow
import com.splitandmerge.mkvslice.ui.components.Tag

/** One name by hand: a dialog in the first look, a sheet from below in the second. */
@Composable
internal fun NameEditor(
    viewModel: RenameVideosViewModel,
    row: RenameFileRowState,
    patterns: List<CleanupPatternEntity>,
    chosen: Set<String>,
    hasNumber: Boolean,
    onClose: () -> Unit
) {
    // What is typed counts at once, so that the final name is right. Leaving without Save takes it back.
    val before = remember(row.id) { viewModel.nameBefore(row) }
    val cancel = {
        viewModel.putNameBack(before)
        onClose()
    }
    val fields: @Composable ColumnScope.() -> Unit = {
        NameFields(
            row = row,
            hasNumber = hasNumber,
            onName = { viewModel.updateManualName(row.id, it) },
            onNumber = { viewModel.toggleAutoSuffix(row.id) },
            steps = { StepsPart(row, patterns, chosen) }
        )
    }
    if (LocalAppLook.current == AppLook.BLOCKS) {
        AppSheet(onDismiss = cancel) {
            SheetPage {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    fields()
                    MainButton("Save", onClose, Modifier.fillMaxWidth())
                    QuietButton("Cancel", cancel, Modifier.fillMaxWidth())
                }
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = cancel,
            title = { Text("Edit name", style = MaterialTheme.typography.titleLarge) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), content = fields) },
            confirmButton = { MainButton("Save", onClose) },
            dismissButton = { QuietButton("Cancel", cancel) }
        )
    }
}

@Composable
internal fun ColumnScope.NameFields(
    row: RenameFileRowState,
    hasNumber: Boolean,
    onName: (String) -> Unit,
    onNumber: () -> Unit,
    steps: @Composable () -> Unit
) {
    var name by rememberSaveable(row.id) { mutableStateOf(row.newBaseName) }
    var showsSteps by rememberSaveable(row.id) { mutableStateOf(false) }
    val words = wordsOf(row)
    Text(
        row.displayName,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textDecoration = TextDecoration.LineThrough
    )
    OutlinedTextField(
        value = name,
        onValueChange = {
            name = it
            onName(it)
        },
        label = { Text("New name") },
        suffix = { Text(row.extension) },
        modifier = Modifier.fillMaxWidth()
    )
    SwitchRow("Add a number if the name is taken", hasNumber, { onNumber() }, hint = "Like (1), so no file is overwritten")
    Text("Final name", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(row.targetName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Tag(words.state, words.tone)
    }
    if (words.note.isNotEmpty()) {
        Text(words.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    QuietButton(if (showsSteps) "Hide the steps" else "How this name was made", { showsSteps = !showsSteps })
    if (showsSteps) steps()
}

package com.splitandmerge.mkvslice.ui.cleanup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.db.entity.CleanupPatternEntity
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppSheet
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.components.RowDivider
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.rename.SheetPage

/** The rules in the order they work: first the ones that came with the app, then the user's own. */
@Composable
internal fun RulesCards(viewModel: CleanupPatternsViewModel, patterns: List<CleanupPatternEntity>, onEdit: (String) -> Unit, onReset: () -> Unit) {
    val (builtIn, own) = patterns.sortedBy { it.orderIndex }.partition { it.isBuiltIn }
    SectionTitle("Built-in rules") {
        if (LocalAppLook.current == AppLook.CLASSIC) QuietButton("Reset", onReset)
    }
    AppCard(spacing = 0) { builtIn.forEach { RuleRow(viewModel, it, onEdit) } }
    if (own.isNotEmpty()) {
        SectionTitle("Your own rules")
        AppCard(spacing = 0) { own.forEach { RuleRow(viewModel, it, onEdit) } }
    }
}

@Composable
private fun RuleRow(viewModel: CleanupPatternsViewModel, rule: CleanupPatternEntity, onEdit: (String) -> Unit) {
    val title = ruleTitle(rule)
    ListRow(
        title,
        subtitle = ruleHint(rule),
        trailing = {
            Row {
                if (!rule.isBuiltIn) {
                    IconButton(onClick = { viewModel.deletePattern(rule.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete $title", tint = MaterialTheme.colorScheme.error)
                    }
                }
                IconButton(onClick = { onEdit(rule.id) }) { Icon(Icons.Default.Edit, contentDescription = "Edit $title") }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = { viewModel.togglePattern(rule.id, it) },
                    modifier = Modifier.semantics { contentDescription = title }
                )
            }
        }
    )
}

/** Makes a rule, or changes one. A pattern that can't be used says so while it is typed, and can't be saved. */
@Composable
internal fun RuleEditor(rule: CleanupPatternEntity?, onSave: (pattern: String, name: String, replacement: String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(rule?.let(::ruleTitle).orEmpty()) }
    var pattern by rememberSaveable { mutableStateOf(rule?.regex.orEmpty()) }
    var replacement by rememberSaveable { mutableStateOf(rule?.replacement.orEmpty()) }
    val error = patternError(pattern)
    val canSave = name.isNotBlank() && pattern.isNotEmpty() && error == null
    val title = if (rule == null) "Add a rule" else "Edit rule"
    // The app's own words for a built-in rule are not a new name for it
    val save = { onSave(pattern, if (rule != null && name == ruleTitle(rule)) rule.label else name, replacement) }

    val fields: @Composable () -> Unit = {
        OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            pattern,
            { pattern = it },
            label = { Text("Pattern (regex)") },
            isError = error != null,
            supportingText = { Text(error ?: "Capitals don't matter.") },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            replacement,
            { replacement = it },
            label = { Text("Replace with") },
            supportingText = { Text("Leave empty to remove what it finds.") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
    if (LocalAppLook.current == AppLook.BLOCKS) {
        AppSheet(onDismiss) {
            SheetPage {
                SectionTitle(title)
                fields()
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SideButton("Cancel", onDismiss, Modifier.weight(1f))
                    MainButton("Save", save, Modifier.weight(1f), enabled = canSave)
                }
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { fields() } },
            confirmButton = { TextButton(onClick = save, enabled = canSave) { Text("Save") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun RulesMenu(onSave: () -> Unit, onLoad: () -> Unit, onReset: () -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val items = listOf(
        Triple("Save rules to a file", "To keep them, or for another phone", onSave) to Icons.Default.Save,
        Triple("Load rules from a file", "Adds what is new", onLoad) to Icons.Default.Folder,
        Triple("Reset built-in rules", "Your own rules stay", onReset) to Icons.Default.Refresh
    )
    IconButton(onClick = { isOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = "More") }
    if (LocalAppLook.current == AppLook.BLOCKS) {
        if (isOpen) {
            AppSheet({ isOpen = false }) {
                SheetPage {
                    AppCard(spacing = 0) {
                        items.forEach { (item, icon) ->
                            ListRow(item.first, subtitle = item.second, lead = { LeadIcon(icon) }, onClick = {
                                isOpen = false
                                item.third()
                            })
                        }
                    }
                }
            }
        }
    } else {
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            items.forEach { (item, _) ->
                DropdownMenuItem(text = { Text(item.first) }, onClick = {
                    isOpen = false
                    item.third()
                })
            }
        }
    }
}

/** Asks before the built-in rules go back to how the app came. */
@Composable
internal fun ResetRulesDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reset built-in rules?") },
        text = { Text("The rules that came with the app go back to how they were, including any you changed or turned off. The rules you added yourself stay.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Reset") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** What loading a file did: how many rules are new, and which were there already. */
@Composable
internal fun RulesLoadedDialog(outcome: RestoreOutcome, onDismiss: () -> Unit) {
    val repeats = outcome.ignoredPatterns
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rules loaded") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                if (outcome.addedCount == 0 && repeats.isEmpty()) {
                    Text("There are no rules in this file.")
                } else {
                    Text(if (outcome.addedCount == 1) "1 new rule added." else "${outcome.addedCount} new rules added.")
                }
                if (repeats.isNotEmpty()) {
                    Text(if (repeats.size == 1) "1 was already here, so it was left out:" else "${repeats.size} were already here, so they were left out:")
                    RepeatRow("In the file", "Here", FontWeight.Bold)
                    repeats.forEach { (inFile, here) ->
                        RowDivider()
                        RepeatRow(inFile, here, FontWeight.Normal)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } }
    )
}

@Composable
private fun RepeatRow(inFile: String, here: String, weight: FontWeight) {
    val style = MaterialTheme.typography.bodySmall.copy(fontWeight = weight)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text(inFile, style = style, modifier = Modifier.weight(1f))
        Text(here, style = style, modifier = Modifier.weight(1f))
    }
}

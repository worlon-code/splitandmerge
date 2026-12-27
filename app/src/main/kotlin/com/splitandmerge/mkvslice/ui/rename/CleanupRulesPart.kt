package com.splitandmerge.mkvslice.ui.rename

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.db.entity.CleanupPatternEntity
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.components.RowDivider
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.SwitchRow
import com.splitandmerge.mkvslice.ui.components.Tag
import com.splitandmerge.mkvslice.ui.components.Tone

internal fun rulesOn(patterns: List<CleanupPatternEntity>, chosen: Set<String>) = "${patterns.count { it.id in chosen }} of ${patterns.size} on"

/** The rules in their order, each with a switch for this batch alone, or the form for a new one. */
@Composable
internal fun RulesPart(viewModel: RenameVideosViewModel, patterns: List<CleanupPatternEntity>, startsWithForm: Boolean = false) {
    val chosen by viewModel.selectedPatternIds.collectAsState()
    var isAdding by rememberSaveable { mutableStateOf(startsWithForm) }
    if (isAdding) {
        RuleForm(viewModel) { isAdding = false }
    } else {
        RulesList(patterns, chosen, viewModel::togglePatternSelection, viewModel::toggleAllPatternsSelection) { isAdding = true }
    }
}

@Composable
internal fun RulesList(
    patterns: List<CleanupPatternEntity>,
    chosen: Set<String>,
    onToggle: (String) -> Unit,
    onToggleAll: (Boolean) -> Unit,
    onAdd: () -> Unit
) {
    var showsPatterns by rememberSaveable { mutableStateOf(false) }
    SectionTitle("Cleanup rules · ${rulesOn(patterns, chosen)}") {
        if (patterns.isNotEmpty()) QuietButton(if (showsPatterns) "Hide patterns" else "Show patterns", { showsPatterns = !showsPatterns })
    }
    Text(
        "The switches count for these files only. Your saved rules stay as they are.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
    AppCard(spacing = 0) {
        if (patterns.isEmpty()) {
            Text("There are no rules yet. Add one below.", style = MaterialTheme.typography.bodyMedium)
        } else {
            val areAllOn = patterns.all { it.id in chosen }
            SwitchRow("All rules", areAllOn, { onToggleAll(!areAllOn) })
            RowDivider()
            patterns.sortedBy { it.orderIndex }.forEach { rule ->
                val pattern = if (rule.replacement.isEmpty()) rule.regex else "${rule.regex} → \"${rule.replacement}\""
                SwitchRow(
                    rule.label.ifEmpty { rule.regex },
                    checked = rule.id in chosen,
                    onChange = { onToggle(rule.id) },
                    hint = pattern.takeIf { showsPatterns }
                )
            }
        }
    }
    QuietButton("Add a rule", onAdd, icon = Icons.Default.Add)
}

@Composable
internal fun RuleForm(viewModel: RenameVideosViewModel, onClose: () -> Unit) {
    val form by viewModel.inlineCreateState.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("New rule")
        OutlinedTextField(
            value = form.regex,
            onValueChange = viewModel::updateInlineRegex,
            label = { Text("Pattern to find (regex)") },
            placeholder = { Text("\\s*(1080p|720p).*") },
            isError = form.regexError != null,
            supportingText = {
                Text(form.regexError ?: if (form.replacement.isEmpty()) "What it finds is removed. Capitals don't matter." else "What it finds is replaced. Capitals don't matter.")
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = form.label,
            onValueChange = viewModel::updateInlineLabel,
            label = { Text("Label (optional)") },
            placeholder = { Text("Remove quality tags") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = form.replacement,
            onValueChange = viewModel::updateInlineReplacement,
            label = { Text("Replace with (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SideButton("Cancel", {
                viewModel.resetInlineCreateForm()
                onClose()
            }, Modifier.weight(1f))
            MainButton("Add rule", {
                viewModel.createInlinePattern()
                // A pattern that isn't valid stays in the form, with what is wrong with it
                if (viewModel.inlineCreateState.value.regexError == null) onClose()
            }, Modifier.weight(1f), enabled = form.regex.isNotBlank() && !form.isSaving)
        }
    }
}

/** How the rules made a name, one rule after the other. */
@Composable
internal fun StepsPart(row: RenameFileRowState, patterns: List<CleanupPatternEntity>, chosen: Set<String>) {
    val steps = getRegexChainSteps(row.originalBaseName, patterns, chosen)
    SectionTitle("How this name was made")
    AppCard {
        StepName("Starts as", row.originalBaseName)
        steps.forEachIndexed { index, step ->
            RowDivider()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${index + 1}. ${step.label}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (step.didModify) Tag("Changed", Tone.MAIN) else Tag("No match")
            }
            if (step.didModify) {
                Text(
                    step.inputBefore,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textDecoration = TextDecoration.LineThrough
                )
                Text(step.outputAfter, style = MaterialTheme.typography.bodySmall)
            }
        }
        RowDivider()
        StepName(if (row.newBaseName == steps.lastOrNull()?.outputAfter?.trim()) "Ends as" else "Ends as, after tidying or your own edit", row.newBaseName)
    }
}

@Composable
private fun StepName(title: String, name: String) {
    Column {
        Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(name, style = MaterialTheme.typography.titleSmall)
    }
}

/** For a sheet: it scrolls when the rules don't fit. */
@Composable
internal fun SheetPage(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), content = content)
}

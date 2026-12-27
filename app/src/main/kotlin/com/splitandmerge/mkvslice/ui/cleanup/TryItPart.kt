package com.splitandmerge.mkvslice.ui.cleanup

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.splitandmerge.mkvslice.data.db.entity.CleanupPatternEntity
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.BarRow
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.Tag
import com.splitandmerge.mkvslice.ui.components.Tone

private fun resultOf(state: CleanupState) = withEnding(state.sampleOutput, state.sampleInput).ifEmpty { "Nothing is left of this name" }

@Composable
internal fun TryItCard(viewModel: CleanupPatternsViewModel, state: CleanupState) {
    AppCard(tone = Tone.MAIN, spacing = 8) {
        Text("Try it", style = MaterialTheme.typography.titleSmall)
        NameField(viewModel, state)
        Result(state)
    }
}

/** The name before and after. A tap leads to where another name can be typed. */
@Composable
internal fun SampleCard(state: CleanupState, onClick: () -> Unit) {
    AppCard(tone = Tone.MAIN, onClick = onClick) {
        Text(state.sampleInput, style = MaterialTheme.typography.bodySmall, textDecoration = TextDecoration.LineThrough)
        Text(resultOf(state), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        Text("Tap to test another name", style = MaterialTheme.typography.bodySmall)
    }
}

/** A name to type, what comes out, and how it got there. */
@Composable
internal fun TestPart(viewModel: CleanupPatternsViewModel, state: CleanupState) {
    if (LocalAppLook.current == AppLook.BLOCKS) {
        AppCard(spacing = 10) {
            NameField(viewModel, state)
            MarkedName(state.sampleInput, state.patterns)
        }
        AppCard(tone = Tone.MAIN) { Result(state) }
        SectionTitle("Rules that matched")
        val matched = matchedRules(state.sampleInput, state.patterns)
        if (matched.isEmpty()) Text("No rule finds anything in this name.", style = MaterialTheme.typography.bodyMedium)
        Column {
            matched.forEachIndexed { index, step ->
                BarRow { ListRow(step.label, subtitle = foundText(step), trailing = { Text("${index + 1}") }) }
            }
        }
    } else {
        TryItCard(viewModel, state)
        SectionTitle("Step by step")
        AppCard(spacing = 0) {
            nameSteps(state.sampleInput, state.patterns).forEachIndexed { index, step ->
                ListRow(step.name.ifBlank { "Nothing is left" }, subtitle = step.what, trailing = { Tag("${index + 1}") }, maxTitleLines = 4)
            }
        }
    }
}

@Composable
private fun NameField(viewModel: CleanupPatternsViewModel, state: CleanupState) {
    OutlinedTextField(
        value = state.sampleInput,
        onValueChange = viewModel::updateSampleInput,
        label = { Text("File name") },
        textStyle = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun Result(state: CleanupState) {
    Text("Becomes", style = MaterialTheme.typography.bodySmall)
    Text(resultOf(state), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
}

/** The typed name, with a colour behind the words that go. */
@Composable
private fun MarkedName(name: String, patterns: List<CleanupPatternEntity>) {
    val colors = MaterialTheme.colorScheme
    val words = buildAnnotatedString {
        append(name)
        removedRanges(name, patterns).forEach { range ->
            addStyle(SpanStyle(background = colors.primaryContainer, color = colors.onPrimaryContainer), range.first, range.last + 1)
        }
    }
    Text(words, style = MaterialTheme.typography.bodySmall)
}

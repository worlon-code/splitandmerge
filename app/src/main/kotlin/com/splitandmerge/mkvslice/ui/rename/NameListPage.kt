package com.splitandmerge.mkvslice.ui.rename

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.db.entity.CleanupPatternEntity
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.domain.rename.RenameDecision
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.cleanup.ruleTitle
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppSheet
import com.splitandmerge.mkvslice.ui.components.BarRow
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.ListWithButton
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.NoticeBar
import com.splitandmerge.mkvslice.ui.components.PieceBlocks
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.components.StatsCard
import com.splitandmerge.mkvslice.ui.components.Tag
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.ui.progress.PieceState

/** Above this many files a block for each one would be too thin to see. */
private const val MOST_BLOCKS = 40

private enum class RulesSheet { LIST, FORM }

/** The new names, before anything is renamed. */
@Composable
internal fun NamesPage(
    viewModel: RenameVideosViewModel,
    files: List<RenameFileRowState>,
    openId: String?,
    notice: String?,
    isTablet: Boolean
) {
    val patterns by viewModel.cleanupPatterns.collectAsState(initial = emptyList())
    val chosen by viewModel.selectedPatternIds.collectAsState()
    val withNumber by viewModel.perRowAutoSuffix.collectAsState()
    var editedId by rememberSaveable { mutableStateOf<String?>(null) }
    var sheet by rememberSaveable { mutableStateOf<RulesSheet?>(null) }
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS
    // The first look has room for the rules beside the list. The second one keeps them on top as chips.
    val hasPane = isTablet && !isBlocks

    val buttons: @Composable () -> Unit = {
        val count = willChange(files)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            SideButton("Cancel", viewModel::cancelToIdle, Modifier.weight(1f))
            MainButton("Rename $count", { viewModel.executeRename() }, Modifier.weight(1f), enabled = count > 0)
        }
    }
    val list: @Composable () -> Unit = {
        ListWithButton(spacing = if (isBlocks) 0.dp else 8.dp, button = { if (!hasPane) buttons() }) {
            if (!hasPane) {
                item {
                    if (isBlocks) {
                        RuleChips(patterns, chosen, viewModel::togglePatternSelection, { sheet = RulesSheet.LIST }, { sheet = RulesSheet.FORM })
                    } else {
                        AppCard {
                            ListRow(
                                "Cleanup rules",
                                subtitle = rulesOn(patterns, chosen),
                                lead = { LeadIcon(Icons.Default.CleaningServices) },
                                trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                                onClick = { sheet = RulesSheet.LIST }
                            )
                        }
                    }
                }
            }
            item {
                Column {
                    if (isBlocks) NameFigures(files)
                    if (notice != null) NoticeBar(notice, Modifier.padding(top = 8.dp))
                    if (isBlocks) {
                        Row {
                            QuietButton("Select all", viewModel::selectAll)
                            QuietButton("Select none", viewModel::selectNone)
                        }
                    } else {
                        SectionTitle(countText(files))
                        Row {
                            QuietButton("Select all", viewModel::selectAll)
                            QuietButton("Select none", viewModel::selectNone)
                        }
                    }
                    if (files.any { it.isPickedFile && it.decision == RenameDecision.RENAME }) {
                        Text(
                            "If a new name is taken, a number like (1) is added.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }
            }
            items(files, key = { it.id }) { row ->
                NameRow(
                    row = row,
                    hasNumber = row.id in withNumber,
                    isOpen = hasPane && row.id == openId,
                    onTick = { viewModel.toggleCheck(row.id) },
                    onNumber = { viewModel.toggleAutoSuffix(row.id) },
                    onEdit = { editedId = row.id },
                    onClick = { if (hasPane) viewModel.selectRowForPreview(row.id) else editedId = row.id }
                )
            }
        }
    }

    if (hasPane) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(Modifier.weight(1.15f).fillMaxHeight()) { list() }
            SidePane(Modifier.weight(1f)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    RulesPart(viewModel, patterns)
                    val open = files.find { it.id == openId }
                    if (open != null) {
                        StepsPart(open, patterns, chosen)
                    } else {
                        Text(
                            "Tap a file to see how its name was made.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Box(Modifier.padding(top = 12.dp)) { buttons() }
            }
        }
    } else {
        list()
    }

    sheet?.let { open ->
        AppSheet(onDismiss = {
            sheet = null
            viewModel.resetInlineCreateForm()
        }) {
            SheetPage { RulesPart(viewModel, patterns, startsWithForm = open == RulesSheet.FORM) }
        }
    }
    files.find { it.id == editedId }?.let { row ->
        NameEditor(viewModel, row, patterns, chosen, hasNumber = row.id in withNumber, onClose = { editedId = null })
    }
}

/** The rules of the second look: one tap switches a rule off or on for these files. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RuleChips(patterns: List<CleanupPatternEntity>, chosen: Set<String>, onToggle: (String) -> Unit, onDetails: () -> Unit, onAdd: () -> Unit) {
    Column(Modifier.padding(bottom = 8.dp)) {
        SectionTitle("Rules · ${rulesOn(patterns, chosen)}") { QuietButton("Details", onDetails) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            patterns.sortedBy { it.orderIndex }.forEach { rule ->
                FilterChip(
                    selected = rule.id in chosen,
                    onClick = { onToggle(rule.id) },
                    label = { Text(ruleTitle(rule), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
            FilterChip(
                selected = false,
                onClick = onAdd,
                label = { Text("Rule") },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = "Add a") }
            )
        }
    }
}

@Composable
private fun NameFigures(files: List<RenameFileRowState>) {
    val change = willChange(files)
    val look = files.count { it.isChecked && wordsOf(it).needsALook }
    StatsCard(
        listOfNotNull(
            "$change" to "will change",
            "${files.size - change - look}" to if (files.size - change - look == 1) "stays" else "stay",
            if (look > 0) "$look" to if (look == 1) "needs a look" else "need a look" else null
        )
    ) {
        if (look > 0 && files.size <= MOST_BLOCKS) {
            PieceBlocks(
                files.mapIndexed { index, row ->
                    "${index + 1}" to when {
                        row.isChecked && row.decision == RenameDecision.RENAME -> PieceState.DONE
                        row.isChecked && wordsOf(row).tone == Tone.ERROR -> PieceState.FAILED
                        else -> PieceState.WAITING
                    }
                }
            )
        }
    }
}

@Composable
internal fun NameRow(
    row: RenameFileRowState,
    hasNumber: Boolean,
    isOpen: Boolean,
    onTick: () -> Unit,
    onNumber: () -> Unit,
    onEdit: () -> Unit,
    onClick: () -> Unit
) {
    val words = wordsOf(row)
    val changes = row.decision == RenameDecision.RENAME
    val content: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                words.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (words.title != row.displayName) {
                Text(
                    row.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textDecoration = if (changes) TextDecoration.LineThrough else null,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (words.note.isNotEmpty()) {
                Text(
                    words.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (words.tone == Tone.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Picked files always get a number, so only the files of a folder ask for it
            if (!row.isPickedFile && (row.decision == RenameDecision.SKIP_COLLISION || (hasNumber && row.isChecked))) {
                FilterChip(
                    selected = hasNumber,
                    onClick = onNumber,
                    label = { Text("Add a number") },
                    leadingIcon = if (hasNumber) ({ Icon(Icons.Default.Check, contentDescription = null) }) else null
                )
            }
        }
    }
    val tick: @Composable () -> Unit = { Checkbox(checked = row.isChecked, onCheckedChange = { onTick() }) }
    val pencil: @Composable () -> Unit = { IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit name") } }

    if (LocalAppLook.current == AppLook.BLOCKS) {
        val barColor = when {
            words.tone == Tone.ERROR -> MaterialTheme.colorScheme.error
            changes -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outlineVariant
        }
        BarRow(barColor = barColor, isOpen = isOpen, onClick = onClick) {
            tick()
            content(Modifier.weight(1f))
            if (changes) Text("Rename", style = MaterialTheme.typography.bodySmall) else Tag(words.state, words.tone)
            pencil()
        }
    } else {
        AppCard(
            tone = if (isOpen) Tone.CHOSEN else Tone.PLAIN,
            onClick = onClick,
            padding = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                tick()
                content(Modifier.weight(1f))
                if (!changes) Tag(words.state, words.tone)
                pencil()
            }
        }
    }
}

package com.splitandmerge.mkvslice.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.data.settings.ThemeMode
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.Segments
import com.splitandmerge.mkvslice.ui.components.SizeField
import com.splitandmerge.mkvslice.ui.components.SwitchRow
import com.splitandmerge.mkvslice.ui.components.Tag
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.ui.components.rememberFolderName
import com.splitandmerge.mkvslice.util.format.sizeInputText

private val arrow: @Composable () -> Unit = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) }

@Composable
internal fun ClassicChoices(choices: SettingsChoices, links: SettingsLinks) {
    val viewModel = choices.viewModel
    val state by viewModel.state.collectAsState()
    val isExempt by viewModel.isIgnoringBatteryOptimizations.collectAsState()
    val label = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)

    SectionTitle("Appearance")
    AppCard(spacing = 10) {
        Text("Design", style = label)
        LookPicker(state.look, state.color, viewModel::updateLook)
        Text("Colour", style = label)
        ColorPicker(state.look, state.color, viewModel::updateColor)
        Text("App icon", style = label)
        IconPicker(state.iconDesign, state.look, state.color, viewModel::updateIconDesign)
        Text("Light or dark", style = label)
        ThemePicker("System", state.themeMode, viewModel::updateTheme)
    }

    SectionTitle("Output")
    AppCard(spacing = 0) {
        ListRow(
            "Save to",
            subtitle = rememberFolderName(state.defaultOutputFolder).ifEmpty { "Not set" },
            lead = { LeadIcon(Icons.Default.Folder) },
            trailing = arrow,
            onClick = choices.onPickFolder
        )
    }

    SectionTitle("Jobs")
    AppCard(spacing = 0) {
        ListRow(
            "Largest part size",
            subtitle = "${sizeInputText(state.defaultCapGb)} GB · used when you split",
            lead = { LeadIcon(Icons.Default.CallSplit) },
            trailing = arrow,
            onClick = choices.onPartSize
        )
        SwitchRow("Keep screen on while working", state.keepScreenOn, viewModel::toggleKeepScreenOn)
        ListRow(
            "Run without battery limits",
            subtitle = if (isExempt) "On. A tap opens Android's list, where you can take it back." else "Stops the system from pausing long jobs",
            trailing = { Tag(if (isExempt) "On" else "Set up", Tone.CHOSEN) },
            onClick = rememberBatteryAction(isExempt)
        )
        SwitchRow("Copy parts first when merging", state.improveReliability, viewModel::toggleReliability, hint = COPY_FIRST_HINT)
    }

    SectionTitle("Titles")
    AppCard(spacing = 0) {
        LinkRow("Cleanup rules", "Words to take out of file names", Icons.Default.CleaningServices, links.onCleanupRules)
        LinkRow("Rename videos", "Clean up many names at once", Icons.Default.Edit, links.onRenameVideos)
    }
}

@Composable
internal fun BlocksChoices(choices: SettingsChoices) {
    val viewModel = choices.viewModel
    val state by viewModel.state.collectAsState()
    val isExempt by viewModel.isIgnoringBatteryOptimizations.collectAsState()

    SectionTitle("Design")
    LookPicker(state.look, state.color, viewModel::updateLook)

    SectionTitle("Colour")
    ColorPicker(state.look, state.color, viewModel::updateColor)

    SectionTitle("App icon")
    IconPicker(state.iconDesign, state.look, state.color, viewModel::updateIconDesign)

    SectionTitle("Light or dark")
    ThemePicker("Auto", state.themeMode, viewModel::updateTheme)

    SectionTitle("Output")
    AppCard(spacing = 0) {
        ListRow(
            "Folder",
            subtitle = rememberFolderName(state.defaultOutputFolder).ifEmpty { "Not set" },
            trailing = arrow,
            onClick = choices.onPickFolder
        )
        ListRow(
            "Size limit per part",
            trailing = { Tag("${sizeInputText(state.defaultCapGb)} GB", Tone.CHOSEN) },
            onClick = choices.onPartSize
        )
        SwitchRow("Copy parts first when merging", state.improveReliability, viewModel::toggleReliability, hint = COPY_FIRST_HINT)
    }

    SectionTitle("Long jobs")
    AppCard(spacing = 0) {
        SwitchRow("Screen stays on", state.keepScreenOn, viewModel::toggleKeepScreenOn)
        val openBattery = rememberBatteryAction(isExempt)
        SwitchRow("No battery limits", isExempt, { openBattery() }, hint = "Stops the system from pausing long jobs")
    }
}

/** The pages behind Settings. On a phone in the first look, "Titles" already holds the two about names. */
@Composable
internal fun MoreRows(viewModel: SettingsViewModel, links: SettingsLinks, isTablet: Boolean) {
    val state by viewModel.state.collectAsState()
    if (LocalAppLook.current == AppLook.BLOCKS) {
        SectionTitle("More")
        AppCard(spacing = 0) {
            ListRow("Title cleanup rules", trailing = arrow, onClick = links.onCleanupRules)
            ListRow("Rename videos", trailing = arrow, onClick = links.onRenameVideos)
            ListRow("How to use", trailing = arrow, onClick = links.onHelp)
            ListRow("Logs", trailing = arrow, onClick = links.onLogs)
            ListRow("Licences", trailing = arrow, onClick = links.onLicences)
            ListRow("Updates · ${state.currentVersion}", trailing = arrow, onClick = links.onUpdates)
        }
        DeveloperCards()
        return
    }
    SectionTitle("Help and about")
    AppCard(spacing = 0) {
        LinkRow("How to use", "Short guides", Icons.AutoMirrored.Filled.Help, links.onHelp)
        LinkRow("Diagnostic logs", "Kept 7 days, never sent", Icons.Default.BugReport, links.onLogs)
        LinkRow("Open source licences", null, Icons.Default.Info, links.onLicences)
        if (!isTablet) LinkRow("Check for updates", "Version ${state.currentVersion}", Icons.Default.SystemUpdate, links.onUpdates)
    }
    // Wide enough to do it right here
    if (isTablet) {
        SectionTitle("Version")
        UpdateCard(viewModel)
    }
    DeveloperCards()
}

@Composable
private fun LinkRow(title: String, subtitle: String?, icon: ImageVector, onClick: () -> Unit) =
    ListRow(title, subtitle = subtitle, lead = { LeadIcon(icon) }, trailing = arrow, onClick = onClick)

@Composable
internal fun ThemePicker(system: String, selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val modes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)
    Segments(listOf(system, "Light", "Dark"), modes.indexOf(selected), { onSelect(modes[it]) })
}

@Composable
internal fun PartSizeDialog(sizeGb: Float, onSave: (Float) -> Unit, onDismiss: () -> Unit) {
    var size by remember { mutableStateOf<Float?>(sizeGb) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Largest part size") },
        text = { SizeField(sizeGb = sizeGb, onSizeChange = { size = it }, label = "Size in GB") },
        confirmButton = { TextButton(onClick = { size?.let(onSave) }, enabled = size != null) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private const val COPY_FIRST_HINT = "Slightly slower, but keeps more of the file information"

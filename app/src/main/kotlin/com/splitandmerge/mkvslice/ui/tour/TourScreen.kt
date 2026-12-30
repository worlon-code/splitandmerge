package com.splitandmerge.mkvslice.ui.tour

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.data.settings.SettingsState
import com.splitandmerge.mkvslice.data.settings.ThemeMode
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.settings.ColorPicker
import com.splitandmerge.mkvslice.ui.settings.LookPicker
import com.splitandmerge.mkvslice.ui.settings.ThemePicker
import com.splitandmerge.mkvslice.ui.star.StarCard

private const val PAGES = 3

/** Three short pages before the first use: what the app does, how its jobs run, and how it should look. */
@Composable
fun TourScreen(
    settings: SettingsState,
    onLook: (AppLook) -> Unit,
    onColor: (Int) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onDone: () -> Unit
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val isLast = page == PAGES - 1
    BackHandler(enabled = page > 0) { page-- }

    Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxHeight().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "${page + 1} of $PAGES",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                QuietButton("Skip", onDone)
            }
            // A new page starts at its top
            key(page) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)
                ) {
                    when (page) {
                        0 -> WhatItDoes()
                        1 -> HowJobsRun()
                        else -> HowItLooks(settings, onLook, onColor, onTheme)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    repeat(PAGES) {
                        val color = if (it == page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                    }
                }
                if (page > 0) QuietButton("Back", { page-- })
                MainButton(if (isLast) "Choose where to save" else "Next", { if (isLast) onDone() else page++ })
            }
        }
    }
}

@Composable
private fun WhatItDoes() {
    Heading("Welcome to Video Splitter", "It cuts big videos into parts and joins them again, without losing quality.")
    AppCard(spacing = 0) {
        Fact("Split", "Cut a video into a number of parts, or into parts of a size", Icons.Default.CallSplit)
        Fact("Merge", "Join the parts to one video again", Icons.Default.CallMerge)
        Fact("Tidy up", "Clean up file names, choose which sound plays first, and make videos jump smoothly", Icons.Default.CleaningServices)
    }
    StarCard()
}

@Composable
private fun HowJobsRun() {
    Heading("Start a job and carry on", "Everything happens on this phone.")
    AppCard(spacing = 0) {
        Fact("You can leave the app", "The notification shows how far a job is, and Jobs lists all of them", Icons.Default.Notifications)
        Fact("Jobs wait for each other", "Add as many as you like. A split that was interrupted can go on where it stopped", Icons.Default.PlayArrow)
        Fact("Your videos stay yours", "They are never uploaded, and splitting never changes the original", Icons.Default.Lock)
    }
}

@Composable
private fun HowItLooks(settings: SettingsState, onLook: (AppLook) -> Unit, onColor: (Int) -> Unit, onTheme: (ThemeMode) -> Unit) {
    Heading("Choose how it looks", "You can change all of this in Settings later.")
    val label = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
    Text("Design", style = label)
    LookPicker(settings.look, settings.color, onLook)
    Text("Colour", style = label)
    ColorPicker(settings.look, settings.color, onColor)
    Text("Light or dark", style = label)
    ThemePicker("System", settings.themeMode, onTheme)
}

@Composable
private fun Heading(title: String, text: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Fact(title: String, text: String, icon: ImageVector) = ListRow(title, subtitle = text, lead = { LeadIcon(icon) })

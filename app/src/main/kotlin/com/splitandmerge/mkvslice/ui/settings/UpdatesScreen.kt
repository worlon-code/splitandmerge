package com.splitandmerge.mkvslice.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.data.update.UpdateState
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.Note
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.ProgressLine
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.StatsCard
import com.splitandmerge.mkvslice.ui.components.Tone
import java.util.Locale

/** Looks for a newer version of the app, and brings and installs it. */
@Composable
fun UpdatesScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    RefreshOnReturn(viewModel)
    Scaffold(topBar = { AppTopBar("Updates", onBack = onBack) }) { padding ->
        if (LocalAppLook.current == AppLook.BLOCKS) {
            BlocksUpdates(viewModel, onBack, Modifier.padding(padding))
        } else {
            PageWithButton(modifier = Modifier.padding(padding), button = {}) { UpdateCard(viewModel) }
        }
    }
}

/** Everything about updates in one card, with the button that fits. */
@Composable
internal fun UpdateCard(viewModel: SettingsViewModel) {
    val state by viewModel.state.collectAsState()
    val update by viewModel.updateState.collectAsState()
    val words = updateWords(update, state.currentVersion)
    if (update is UpdateState.Error) Note(words.text, title = words.title, tone = Tone.ERROR)
    AppCard(spacing = 8) {
        if (update is UpdateState.Error) {
            Text("Version ${state.currentVersion}", style = MaterialTheme.typography.titleMedium)
        } else {
            Text(words.title, style = MaterialTheme.typography.titleMedium)
            if (words.text.isNotEmpty()) Text(words.text, style = MaterialTheme.typography.bodyMedium)
        }
        (update as? UpdateState.Available)?.let { WhatChanged(it.changelog) }
        UpdateProgress(update)
        UpdateButton(viewModel, update, Modifier.fillMaxWidth())
    }
}

@Composable
private fun BlocksUpdates(viewModel: SettingsViewModel, onLater: () -> Unit, modifier: Modifier) {
    val state by viewModel.state.collectAsState()
    val update by viewModel.updateState.collectAsState()
    val words = updateWords(update, state.currentVersion)
    PageWithButton(
        modifier = modifier.fillMaxSize(),
        button = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (update is UpdateState.Available) SideButton("Later", onLater, Modifier.weight(1f))
                UpdateButton(viewModel, update, Modifier.weight(1f))
            }
        }
    ) {
        when (val current = update) {
            is UpdateState.Available -> {
                StatsCard(listOf(current.versionName to "new", megabytes(current.size) to "size"))
                if (current.changelog.isNotEmpty()) AppCard { WhatChanged(current.changelog) }
            }
            is UpdateState.UpToDate -> StatsCard(listOf(state.currentVersion to "installed", "✓" to "up to date"))
            is UpdateState.Downloading -> {
                StatsCard(listOf("${percent(current)}%" to "downloaded")) { UpdateProgress(current) }
                Text(words.text, style = MaterialTheme.typography.bodyMedium)
            }
            is UpdateState.Error -> {
                StatsCard(listOf(state.currentVersion to "installed"))
                Note(words.text, title = words.title, tone = Tone.ERROR)
            }
            is UpdateState.Idle -> StatsCard(listOf(state.currentVersion to "installed"))
            else -> {
                StatsCard(listOf(state.currentVersion to "installed")) { UpdateProgress(current) }
                AppCard {
                    Text(words.title, style = MaterialTheme.typography.titleMedium)
                    if (words.text.isNotEmpty()) Text(words.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.WhatChanged(changes: List<String>) {
    if (changes.isEmpty()) return
    Text("What changed", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
    changes.forEach { change ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(start = 8.dp)) {
            Text("•", style = MaterialTheme.typography.bodyMedium)
            Text(change, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun UpdateProgress(update: UpdateState) {
    when (update) {
        is UpdateState.Downloading -> ProgressLine(update.progress)
        is UpdateState.Checking, is UpdateState.Verifying, is UpdateState.Installing -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        else -> {}
    }
}

/** The one thing to do next. While the app is busy, looking again has to wait. */
@Composable
private fun UpdateButton(viewModel: SettingsViewModel, update: UpdateState, modifier: Modifier) {
    when (update) {
        is UpdateState.Available -> MainButton("Download", { viewModel.downloadUpdate(update) }, modifier)
        is UpdateState.NeedsInstallPermission -> MainButton("Open Android settings", viewModel::launchInstallSettings, modifier)
        is UpdateState.ReadyToInstall -> MainButton("Install now", viewModel::installUpdate, modifier)
        else -> SideButton(
            when (update) {
                is UpdateState.UpToDate -> "Check again"
                is UpdateState.Error -> "Try again"
                else -> "Check for updates"
            },
            viewModel::checkForUpdates,
            modifier,
            icon = Icons.Default.Refresh,
            enabled = !update.isBusy
        )
    }
}

internal val UpdateState.isBusy: Boolean
    get() = this is UpdateState.Checking || this is UpdateState.Downloading || this is UpdateState.Verifying || this is UpdateState.Installing

internal class UpdateWords(val title: String, val text: String)

internal fun updateWords(update: UpdateState, version: String): UpdateWords = when (update) {
    is UpdateState.Idle -> UpdateWords("Version $version", "")
    is UpdateState.Checking -> UpdateWords("Version $version", "Checking…")
    is UpdateState.UpToDate -> UpdateWords("Version $version", "You are up to date.")
    is UpdateState.Available -> UpdateWords("Version ${update.versionName} is ready", megabytes(update.size))
    is UpdateState.Downloading -> UpdateWords("Downloading · ${percent(update)}%", "The file is checked before it is installed.")
    is UpdateState.Verifying -> UpdateWords("Checking the file…", "")
    is UpdateState.NeedsInstallPermission ->
        UpdateWords("One permission needed", "Android must allow Video Splitter to install its own update.")
    is UpdateState.ReadyToInstall -> UpdateWords("Ready to install", "The app restarts. Your jobs and settings stay.")
    is UpdateState.Installing -> UpdateWords("Installing…", "")
    is UpdateState.Installed -> UpdateWords("Installed", "")
    is UpdateState.Error -> UpdateWords("That did not work", update.reason)
}

private fun percent(update: UpdateState.Downloading) = (update.progress * 100).toInt()

private fun megabytes(bytes: Long) = String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))

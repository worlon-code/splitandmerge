package com.splitandmerge.mkvslice.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.FolderValidationDialog
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.library.MainBottomBar
import com.splitandmerge.mkvslice.ui.library.MainRail
import com.splitandmerge.mkvslice.ui.library.MainTab
import timber.log.Timber

/** Where the rows of Settings lead to. */
class SettingsLinks(
    val onCleanupRules: () -> Unit = {},
    val onRenameVideos: () -> Unit = {},
    val onHelp: () -> Unit = {},
    val onLogs: () -> Unit = {},
    val onLicences: () -> Unit = {},
    val onUpdates: () -> Unit = {}
)

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, links: SettingsLinks, onSelectTab: (MainTab) -> Unit) {
    val validation by viewModel.validationResult.collectAsState()
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600
    var isSizeOpen by rememberSaveable { mutableStateOf(false) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.updateOutputFolder(uri.toString())
    }
    RefreshOnReturn(viewModel)

    Row(modifier = Modifier.fillMaxSize()) {
        if (isTablet) MainRail(MainTab.SETTINGS, onSelectTab)
        Scaffold(
            topBar = { AppTopBar("Settings") },
            bottomBar = { if (!isTablet) MainBottomBar(MainTab.SETTINGS, onSelectTab) }
        ) { padding ->
            Row(modifier = Modifier.fillMaxSize().padding(padding)) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp)
                ) {
                    val choices = SettingsChoices(viewModel, { folderPicker.launch(null) }, { isSizeOpen = true })
                    if (LocalAppLook.current == AppLook.BLOCKS) BlocksChoices(choices) else ClassicChoices(choices, links)
                    if (!isTablet) MoreRows(viewModel, links, isTablet = false)
                }
                if (isTablet) {
                    SidePane(modifier = Modifier.weight(1f)) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                        ) { MoreRows(viewModel, links, isTablet = true) }
                    }
                }
            }
        }
    }

    if (isSizeOpen) {
        val state by viewModel.state.collectAsState()
        PartSizeDialog(
            sizeGb = state.defaultCapGb,
            onSave = {
                viewModel.updateCapGb(it)
                isSizeOpen = false
            },
            onDismiss = { isSizeOpen = false }
        )
    }
    FolderValidationDialog(
        validation = validation,
        onPickAgain = {
            viewModel.onPickFolderAgain()
            folderPicker.launch(null)
        },
        onDismiss = viewModel::dismissValidation
    )
}

/** The answers given in Android's own settings show as soon as the app is back in front. */
@Composable
internal fun RefreshOnReturn(viewModel: SettingsViewModel) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkBatteryOptimizations()
                viewModel.checkInstallPermission()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

/** What the rows that change a setting need. */
internal class SettingsChoices(val viewModel: SettingsViewModel, val onPickFolder: () -> Unit, val onPartSize: () -> Unit)

/** Asks Android to let the app run without battery limits, or opens Android's list to take that back. */
internal fun openBatterySettings(context: Context, isExempt: Boolean) {
    val intent = if (isExempt) {
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    } else {
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply { data = Uri.parse("package:" + context.packageName) }
    }
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        Timber.tag("Settings").w(e, "Battery optimization intent failed")
    }
}

@Composable
internal fun rememberBatteryAction(isExempt: Boolean): () -> Unit {
    val context = LocalContext.current
    return { openBatterySettings(context, isExempt) }
}

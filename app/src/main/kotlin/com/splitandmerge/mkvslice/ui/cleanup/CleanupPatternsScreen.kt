package com.splitandmerge.mkvslice.ui.cleanup

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.components.SidePane
import kotlinx.coroutines.launch

/** The id that stands for a rule that is still to be made. */
private const val NEW_RULE = "new"

/** The rules that clean up file names, with a name to try them on. */
@Composable
fun CleanupPatternsScreen(viewModel: CleanupPatternsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsState()
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS
    var openRule by rememberSaveable { mutableStateOf<String?>(null) }
    var isResetting by rememberSaveable { mutableStateOf(false) }
    var isTesting by rememberSaveable { mutableStateOf(false) }
    val showsTest = isTesting && !isTablet
    val messages = remember { SnackbarHostState() }
    val (save, load) = rememberRuleFiles(viewModel, messages)

    BackHandler(enabled = showsTest) { isTesting = false }
    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let {
            messages.showSnackbar(it)
            viewModel.clearSnackbarMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(messages) },
        topBar = {
            AppTopBar(
                if (showsTest) "Test a name" else "Cleanup rules",
                onBack = { if (showsTest) isTesting = false else onBack() },
                actions = { if (!showsTest) RulesMenu(save, load) { isResetting = true } }
            )
        }
    ) { padding ->
        val rules: @Composable () -> Unit = {
            RulesCards(viewModel, state.patterns, onEdit = { openRule = it }, onReset = { isResetting = true })
        }
        val page = Modifier.fillMaxSize().padding(padding)
        when {
            isTablet -> Row(page) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(0.52f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)
                ) { TestPart(viewModel, state) }
                SidePane(modifier = Modifier.weight(0.48f)) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    ) {
                        rules()
                        AddButton(isBlocks) { openRule = NEW_RULE }
                    }
                }
            }
            showsTest -> PageWithButton(modifier = page, button = {}) { TestPart(viewModel, state) }
            isBlocks -> PageWithButton(modifier = page, button = { AddButton(true) { openRule = NEW_RULE } }) {
                SampleCard(state) { isTesting = true }
                rules()
            }
            else -> PageWithButton(modifier = page, button = {}) {
                TryItCard(viewModel, state)
                QuietButton("Step by step", { isTesting = true })
                rules()
                AddButton(false) { openRule = NEW_RULE }
            }
        }
    }

    openRule?.let { id ->
        val rule = state.patterns.find { it.id == id }
        // The rules can still be on their way after the phone was turned
        if (rule != null || id == NEW_RULE) {
            RuleEditor(
                rule = rule,
                onSave = { pattern, name, replacement ->
                    if (rule == null) viewModel.addPattern(pattern, name, replacement) else viewModel.updatePattern(rule.id, pattern, name, replacement)
                    openRule = null
                },
                onDismiss = { openRule = null }
            )
        }
    }
    if (isResetting) {
        ResetRulesDialog(
            onConfirm = {
                viewModel.resetToDefaults()
                isResetting = false
            },
            onDismiss = { isResetting = false }
        )
    }
    state.restoreOutcome?.let { RulesLoadedDialog(it, viewModel::clearRestoreOutcome) }
}

@Composable
private fun AddButton(isBlocks: Boolean, onClick: () -> Unit) {
    if (isBlocks) {
        MainButton("Add a rule", onClick, Modifier.fillMaxWidth(), icon = Icons.Default.Add)
    } else {
        QuietButton("Add your own", onClick, icon = Icons.Default.Add)
    }
}

/** Asks where to save the rules, and which file to load them from. */
@Composable
private fun rememberRuleFiles(viewModel: CleanupPatternsViewModel, messages: SnackbarHostState): Pair<() -> Unit, () -> Unit> {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    fun open(what: String, action: () -> Unit?) {
        val isOpen = try {
            action() != null
        } catch (e: Exception) {
            false
        }
        if (!isOpen) scope.launch { messages.showSnackbar(what) }
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) open("The rules could not be saved there") { resolver.openOutputStream(uri)?.let(viewModel::exportBackup) }
    }
    val loader = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) open("That file could not be opened") { resolver.openInputStream(uri)?.let(viewModel::importRestore) }
    }
    return Pair({ saver.launch("mkvslice-cleanup-patterns.json") }, { loader.launch(arrayOf("application/json")) })
}

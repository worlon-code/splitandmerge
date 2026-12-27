package com.splitandmerge.mkvslice.ui.splitconfig

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.transport.TransportSplitter
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppSheet
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.FolderValidationDialog
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.Note
import com.splitandmerge.mkvslice.ui.components.OutputFolderCard
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.PartsStepper
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.Segments
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.components.SwitchRow
import com.splitandmerge.mkvslice.ui.filedetails.CantBeRead
import com.splitandmerge.mkvslice.ui.filedetails.ReadingVideo
import com.splitandmerge.mkvslice.ui.library.rememberSplitFilePicker

/** The settings of a split. A tablet has them on the left, and what comes out on the right. */
@Composable
fun SplitConfigScreen(
    viewModel: SplitConfigViewModel,
    isTablet: Boolean,
    onBack: () -> Unit,
    onOpenDetails: () -> Unit,
    onPickedAnother: (uri: String, filename: String) -> Unit,
    onPickedSeveral: (uris: List<String>) -> Unit,
    onStarted: (jobId: String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val folderProblem by viewModel.validationResult.collectAsState()
    var choosesTracks by rememberSaveable { mutableStateOf(false) }
    var reviews by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.updateOutputFolder(uri.toString())
    }
    val pickAnother = rememberSplitFilePicker(onPickedAnother, onPickedSeveral)
    val showTracks = !state.isByteSplit && state.tracks.isNotEmpty()

    Scaffold(
        topBar = { AppTopBar("Split", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val settings: @Composable () -> Unit = {
            FileCard(state, onOpenDetails)
            SplitSettings(state, viewModel)
        }
        val output: @Composable () -> Unit = {
            SectionTitle("Output")
            NameField(state.baseName, viewModel::updateBaseName)
            OutputFolderCard(state.outputFolder) { folderPicker.launch(null) }
            if (showTracks) TracksCard(state) { choosesTracks = true }
        }
        val start: @Composable () -> Unit = {
            StartButton(state, viewModel) { if (viewModel.isFolderReady()) reviews = true }
        }

        when {
            state.isReading || state.readError != null -> Column(Modifier.padding(padding).padding(horizontal = 16.dp)) {
                FileCard(state, onOpen = null)
                val error = state.readError
                if (error == null) ReadingVideo() else CantBeRead(error, viewModel::readVideo, pickAnother)
            }
            isTablet -> Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(padding).fillMaxSize()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, bottom = 16.dp)
                ) { settings() }
                SidePane(Modifier.weight(1f)) {
                    if (choosesTracks && showTracks) {
                        BackHandler { choosesTracks = false }
                        TrackList(state, viewModel::keepTrack, onDone = { choosesTracks = false })
                    } else {
                        PageWithButton(margin = 0.dp, button = { start() }) {
                            SectionTitle("Preview")
                            SplitPreview(state)
                            output()
                        }
                    }
                }
            }
            else -> PageWithButton(Modifier.padding(padding), button = { start() }) {
                settings()
                SplitPreview(state)
                output()
            }
        }
    }

    if (!isTablet && choosesTracks && showTracks) {
        AppSheet(onDismiss = { choosesTracks = false }) {
            TrackList(
                state, viewModel::keepTrack, onDone = { choosesTracks = false },
                modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp)
            )
        }
    }
    if (reviews) {
        SplitReviewSheet(state, onDismiss = { reviews = false }, onStart = { onStarted(viewModel.startSplitJob(context)) })
    }
    FolderValidationDialog(
        validation = folderProblem,
        onPickAgain = {
            viewModel.onPickFolderAgain()
            folderPicker.launch(null)
        },
        onDismiss = viewModel::dismissValidation
    )
}

/** The video, with a way to everything that is in it. */
@Composable
private fun FileCard(state: SplitConfigState, onOpen: (() -> Unit)?) {
    AppCard(onClick = onOpen, padding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
        ListRow(
            title = state.filename,
            subtitle = state.videoLine,
            lead = { LeadIcon(Icons.Default.Videocam) },
            trailing = onOpen?.let { { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Video details") } }
        )
    }
}

@Composable
private fun SplitSettings(state: SplitConfigState, viewModel: SplitConfigViewModel) {
    AppCard {
        SwitchRow(
            title = "Exact byte copy",
            hint = "Joins back bit for bit. The parts don't play alone.",
            checked = state.isByteSplit,
            onChange = viewModel::updateByteSplit
        )
    }
    if (state.isByteSplit) {
        Note(
            "They look like ordinary videos, but no player can open them. Merge them all in this app to get the original back.",
            title = "These parts will not play on their own"
        )
    }
    SectionTitle("How to split")
    if (!state.isByteSplit) {
        HowToSplit(
            isByNumber = state.isByNumber,
            onByNumber = viewModel::splitByNumber,
            parts = state.partsCount,
            onParts = viewModel::updatePartsCount,
            alsoUnderCap = state.alsoUnderCap,
            onAlsoUnderCap = viewModel::keepUnderCap,
            sizeGb = state.sizeCapGb,
            onSize = viewModel::updateSizeCap
        )
        return
    }
    ByNumberOrSize(state.isByNumber, viewModel::splitByNumber)
    if (state.isByNumber) {
        PartsStepper(state.partsCount, 1..TransportSplitter.MAX_PARTS, viewModel::updatePartsCount)
    } else {
        ByteSizeField(state, viewModel)
    }
}

/** The largest part of an exact byte copy, in MB or GB. */
@Composable
private fun ByteSizeField(state: SplitConfigState, viewModel: SplitConfigViewModel) {
    val error = viewModel.getByteSizeCapError()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = state.byteSizeCapInput,
            onValueChange = viewModel::updateByteSizeCapInput,
            label = { Text("Largest part") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            modifier = Modifier.weight(1f)
        )
        Segments(
            options = listOf("MB", "GB"),
            selected = if (state.byteSplitSizeUnit == SizeUnit.MB) 0 else 1,
            onSelect = { viewModel.updateByteSplitSizeUnit(if (it == 0) SizeUnit.MB else SizeUnit.GB) },
            modifier = Modifier.padding(top = 12.dp).width(130.dp)
        )
    }
}

@Composable
internal fun NameField(name: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = onChange,
        label = { Text("Name") },
        isError = name.isBlank(),
        supportingText = if (name.isBlank()) ({ Text("Enter a name for the parts") }) else null,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun StartButton(state: SplitConfigState, viewModel: SplitConfigViewModel, onClick: () -> Unit) {
    val missing = viewModel.whatIsMissing()
    if (missing != null) {
        Text(missing, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    MainButton(
        text = startSplitText(if (missing == null) state.predictedPartCount else 0, state.isPartCountAGuess),
        onClick = onClick,
        icon = Icons.AutoMirrored.Filled.CallSplit,
        enabled = viewModel.isConfigValid(),
        modifier = Modifier.fillMaxWidth()
    )
}

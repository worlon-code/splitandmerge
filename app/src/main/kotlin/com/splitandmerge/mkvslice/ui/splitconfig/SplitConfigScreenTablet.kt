package com.splitandmerge.mkvslice.ui.splitconfig

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.ui.components.FolderValidationDialog
import com.splitandmerge.mkvslice.ui.components.SizeField
import com.splitandmerge.mkvslice.ui.components.rememberFolderName
import com.splitandmerge.mkvslice.util.format.formatSizeGb

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitConfigScreenTablet(
    viewModel: SplitConfigViewModel,
    onBack: () -> Unit,
    onConfirm: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val validationResult by viewModel.validationResult.collectAsState()
    val scrollState = rememberScrollState()

    val folderPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.updateOutputFolder(uri.toString())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Split Configuration", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        }
    ) { padding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .weight(0.5f)
                    .fillMaxHeight()
                    .verticalScroll(scrollState)
                    .padding(24.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Text(
                        text = "Transport (byte-exact) split",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    androidx.compose.material3.Switch(
                        checked = state.isByteSplit,
                        onCheckedChange = { viewModel.updateByteSplit(it) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (state.isByteSplit) {
                    Text(
                        text = "Warning: Byte-split parts are NOT individually playable. They carry the ordinary .mkv extension but cannot be opened by media players until merged.",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    Text("Split Mode (Byte-exact)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = state.mode == SplitMode.SIZE_CAP_ONLY,
                            onClick = { viewModel.updateMode(SplitMode.SIZE_CAP_ONLY) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) {
                            Text("Size Cap")
                        }
                        SegmentedButton(
                            selected = state.mode == SplitMode.EXACT_PARTS,
                            onClick = { viewModel.updateMode(SplitMode.EXACT_PARTS) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) {
                            Text("Parts")
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))

                    if (state.mode == SplitMode.SIZE_CAP_ONLY) {
                        val sizeCapError = viewModel.getByteSizeCapError()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = state.byteSizeCapInput,
                                onValueChange = { viewModel.updateByteSizeCapInput(it) },
                                label = { Text("Max size per part") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                isError = sizeCapError != null,
                                supportingText = sizeCapError?.let { { Text(it) } },
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            SingleChoiceSegmentedButtonRow(
                                modifier = Modifier.width(130.dp)
                            ) {
                                SegmentedButton(
                                    selected = state.byteSplitSizeUnit == SizeUnit.MB,
                                    onClick = { viewModel.updateByteSplitSizeUnit(SizeUnit.MB) },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                                ) {
                                    Text("MB")
                                }
                                SegmentedButton(
                                    selected = state.byteSplitSizeUnit == SizeUnit.GB,
                                    onClick = { viewModel.updateByteSplitSizeUnit(SizeUnit.GB) },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                                ) {
                                    Text("GB")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    } else if (state.mode == SplitMode.EXACT_PARTS) {
                        OutlinedTextField(
                            value = if (state.partsCount > 0) state.partsCount.toString() else "",
                            onValueChange = {
                                val count = it.toIntOrNull() ?: 0
                                viewModel.updatePartsCount(count)
                            },
                            label = { Text("Number of parts") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                } else {
                    Text("Split Mode", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = state.mode == SplitMode.EXACT_PARTS,
                            onClick = { viewModel.updateMode(SplitMode.EXACT_PARTS) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3)
                        ) {
                            Text("Parts")
                        }
                        SegmentedButton(
                            selected = state.mode == SplitMode.SIZE_CAP_ONLY,
                            onClick = { viewModel.updateMode(SplitMode.SIZE_CAP_ONLY) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3)
                        ) {
                            Text("Size Cap")
                        }
                        SegmentedButton(
                            selected = state.mode == SplitMode.BOTH,
                            onClick = { viewModel.updateMode(SplitMode.BOTH) },
                            shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3)
                        ) {
                            Text("Both")
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))

                    if (state.mode == SplitMode.EXACT_PARTS || state.mode == SplitMode.BOTH) {
                        Text(
                            text = "Number of Parts: ${state.partsCount}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Slider(
                            value = state.partsCount.toFloat(),
                            onValueChange = { viewModel.updatePartsCount(it.toInt()) },
                            valueRange = 2f..50f,
                            steps = 47,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    if (state.mode == SplitMode.SIZE_CAP_ONLY || state.mode == SplitMode.BOTH) {
                        SizeField(
                            sizeGb = state.sizeCapGb,
                            onSizeChange = { viewModel.updateSizeCap(it ?: 0f) },
                            label = "Size Cap per Part (GB)",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                OutlinedTextField(
                    value = state.baseName,
                    onValueChange = { viewModel.updateBaseName(it) },
                    label = { Text("Output Base Name") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (!state.isByteSplit && state.tracks.isNotEmpty()) {
                    TrackPicker(
                        tracks = state.tracks,
                        leftOut = state.leftOut,
                        nothingLeft = state.nothingLeft,
                        onKeep = viewModel::keepTrack
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Text("Output Folder", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = "Folder")
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = rememberFolderName(state.outputFolder).ifEmpty { "Select Output Folder" },
                            fontSize = 14.sp,
                            color = if (state.outputFolder.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { folderPicker.launch(null) }) {
                            Icon(Icons.Default.Folder, contentDescription = "Change")
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(0.5f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    .padding(24.dp)
            ) {
                Text(
                    text = "Split Summary",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text(
                            text = "Estimated Parts Output",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontSize = 18.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (viewModel.isConfigValid() && state.predictedPartCount > 0) {
                                "This will split the video into ${state.predictedPartCount} parts, with each part averaging approximately ${formatSizeGb(state.predictedPartSizeGb)}."
                            } else {
                                "Invalid or incomplete split configuration."
                            },
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontSize = 15.sp,
                            lineHeight = 22.sp
                        )
                    }
                }
                
                Spacer(modifier = Modifier.weight(1f))
                
                Button(
                    onClick = { if (viewModel.isFolderReady()) onConfirm() },
                    enabled = viewModel.isConfigValid(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text("Continue", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        FolderValidationDialog(
            validation = validationResult,
            onPickAgain = {
                viewModel.onPickFolderAgain()
                folderPicker.launch(null)
            },
            onDismiss = { viewModel.dismissValidation() }
        )
    }
}

package com.splitandmerge.mkvslice.ui.defaulttracks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.domain.defaulttracks.AudioChoice
import com.splitandmerge.mkvslice.domain.defaulttracks.SubChoice
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.ChoiceRow
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.SwitchRow

@Composable
internal fun FileEditor(viewModel: DefaultTracksViewModel, file: FileRowState, draft: TrackDraft?, hasOthers: Boolean, margin: Dp) {
    val start = startingChoice(file, draft)
    TrackEditorScreen(
        fileState = file,
        initialAudioChoice = start.audioChoice,
        initialSubChoice = start.subChoice,
        initialForcedSubtitle = start.forcedSubtitle,
        onConfirm = { audio, subtitles, forced -> viewModel.confirmEditor(file.uri, audio, subtitles, forced) },
        onCancel = {
            viewModel.discardDraft(file.uri)
            viewModel.closeEditor()
        },
        onSaveDraft = { audio, subtitles, forced -> viewModel.saveDraft(file.uri, audio, subtitles, forced) },
        onUseForSimilar = if (!hasOthers) null else { audio, subtitles, forced ->
            viewModel.confirmEditor(file.uri, audio, subtitles, forced)
            viewModel.applyToSimilar(file.uri)
        },
        margin = margin
    )
}

/** Which audio and which subtitles of one file play first. Going back keeps what was chosen, for the next look. */
@Composable
fun TrackEditorScreen(
    fileState: FileRowState,
    initialAudioChoice: AudioChoice,
    initialSubChoice: SubChoice,
    initialForcedSubtitle: Boolean,
    onConfirm: (audioChoice: AudioChoice, subChoice: SubChoice, forced: Boolean) -> Unit,
    onCancel: () -> Unit,
    onSaveDraft: (audioChoice: AudioChoice, subChoice: SubChoice, forced: Boolean) -> Unit,
    onUseForSimilar: ((audioChoice: AudioChoice, subChoice: SubChoice, forced: Boolean) -> Unit)? = null,
    margin: Dp = 16.dp
) {
    var audio by remember(fileState.uri, initialAudioChoice) { mutableStateOf(initialAudioChoice) }
    var subtitles by remember(fileState.uri, initialSubChoice) { mutableStateOf(initialSubChoice) }
    var isForced by remember(fileState.uri, initialForcedSubtitle) { mutableStateOf(initialForcedSubtitle) }
    // Only a track that was chosen here can be made to show always
    val canForce = subtitles is SubChoice.Track
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS

    BackHandler { onSaveDraft(audio, subtitles, isForced) }

    PageWithButton(
        margin = margin,
        button = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SideButton("Cancel", onCancel, Modifier.weight(1f))
                MainButton(if (isBlocks) "Save" else "Save choice", { onConfirm(audio, subtitles, isForced && canForce) }, Modifier.weight(1f))
            }
        }
    ) {
        Text(
            fileState.displayName,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
        SectionTitle("Audio that plays first")
        AppCard(spacing = 0) {
            val now = fileState.audioTracks.find { it.flagDefault == 1 } ?: fileState.audioTracks.firstOrNull()
            ChoiceRow(KEEP, audio == AudioChoice.KeepCurrent, { audio = AudioChoice.KeepCurrent }, subtitle = now?.let(::trackTitle) ?: "No audio in this file")
            fileState.audioTracks.forEach { track ->
                val choice = AudioChoice.Track(track.trackNumber)
                ChoiceRow(trackTitle(track), audio == choice, { audio = choice }, subtitle = trackDetails(track))
            }
        }
        SectionTitle("Subtitles")
        AppCard(spacing = 0) {
            val now = fileState.subtitleTracks.find { it.flagDefault == 1 }
            ChoiceRow(KEEP, subtitles == SubChoice.KeepCurrent, { subtitles = SubChoice.KeepCurrent }, subtitle = now?.let(::trackTitle) ?: "None is set")
            ChoiceRow("Off", subtitles == SubChoice.NoneSub, { subtitles = SubChoice.NoneSub })
            fileState.subtitleTracks.forEach { track ->
                val choice = SubChoice.Track(track.trackNumber)
                ChoiceRow(trackTitle(track), subtitles == choice, { subtitles = choice }, subtitle = trackDetails(track))
            }
            SwitchRow(
                "Always show (forced)",
                checked = isForced && canForce,
                onChange = { isForced = it },
                hint = if (canForce) "Players show these subtitles even when subtitles are off." else "Choose a subtitle track first.",
                enabled = canForce
            )
        }
        if (onUseForSimilar != null) {
            SideButton(
                "Use for similar files",
                { onUseForSimilar(audio, subtitles, isForced && canForce) },
                Modifier.fillMaxWidth(),
                icon = Icons.Default.Check
            )
        }
    }
}

private const val KEEP = "Keep as it is"

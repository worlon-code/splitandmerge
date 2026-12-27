package com.splitandmerge.mkvslice.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.components.SideButton

internal fun selectionTitle(count: Int): String = if (count == 0) "Select jobs" else "$count selected"

private fun jobs(count: Int): String = if (count == 1) "1 job" else "$count jobs"

internal fun cancelButtonText(active: Int): String = if (active == 0) "Cancel jobs" else "Cancel ${jobs(active)}"

internal fun deleteButtonText(ended: Int): String = if (ended == 0) "Delete jobs" else "Delete ${jobs(ended)}"

/** What to say before jobs leave the list, with a word on the [active] ones, which can't yet. */
internal fun deleteQuestion(active: Int): String {
    val rest = when (active) {
        0 -> ""
        1 -> " 1 selected job still runs or waits. It stays in the list until you cancel it."
        else -> " $active selected jobs still run or wait. They stay in the list until you cancel them."
    }
    return "They only leave this list. Your videos and finished parts stay where they are. " +
        "You can't retry or resume a job after this.$rest"
}

/** What can be done with the [chosen] jobs. Each button says how many it is for, and asks before it does anything. */
@Composable
internal fun SelectionBar(chosen: List<Job>, onCancel: (List<Job>) -> Unit, onDelete: (List<Job>) -> Unit, modifier: Modifier = Modifier) {
    var isAskingToCancel by remember { mutableStateOf(false) }
    var isAskingToDelete by remember { mutableStateOf(false) }
    val (active, ended) = chosen.partition { it.isActive }

    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            SideButton(
                cancelButtonText(active.size),
                onClick = { isAskingToCancel = true },
                icon = Icons.Default.Close,
                enabled = active.isNotEmpty(),
                modifier = Modifier.weight(1f)
            )
            QuietButton(
                deleteButtonText(ended.size),
                onClick = { isAskingToDelete = true },
                icon = Icons.Default.Delete,
                enabled = ended.isNotEmpty(),
                isDanger = true,
                modifier = Modifier.weight(1f)
            )
        }
    }

    // A job can end while the question is open, so each question goes away when nothing is left to do
    if (isAskingToCancel && active.isNotEmpty()) {
        Question(
            title = "Cancel ${jobs(active.size)}?",
            text = "What runs now stops, and what waits won't start. Your videos and finished parts stay where they are. " +
                "Cancelled jobs stay in this list, so that you can retry them.",
            yes = if (active.size == 1) "Cancel job" else "Cancel jobs",
            onYes = { onCancel(active) },
            onClose = { isAskingToCancel = false }
        )
    }
    if (isAskingToDelete && ended.isNotEmpty()) {
        Question(
            title = "Delete ${jobs(ended.size)} from the list?",
            text = deleteQuestion(active.size),
            yes = "Delete",
            onYes = { onDelete(ended) },
            onClose = { isAskingToDelete = false }
        )
    }
}

@Composable
private fun Question(title: String, text: String, yes: String, onYes: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            MainButton(yes, onClick = {
                onClose()
                onYes()
            })
        },
        dismissButton = { QuietButton("Keep", onClick = onClose) }
    )
}

package com.splitandmerge.mkvslice.ui.cleanup

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** Asks before the built-in cleanup patterns go back to how the app came. */
@Composable
internal fun ResetPatternsDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reset built-in patterns?") },
        text = {
            Text("The patterns that came with the app go back to how they were, including any you changed or turned off. The patterns you added yourself stay.")
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text("Reset") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

package com.splitandmerge.mkvslice.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.util.format.formatFileSize

/** Shows where the new files go and how much room is there. A tap picks another folder. */
@Composable
fun OutputFolderCard(folder: String, onChange: () -> Unit) {
    val name = rememberFolderName(folder)
    val free = rememberFreeSpace(folder)
    AppCard(onClick = onChange, padding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
        ListRow(
            title = "Save to",
            subtitle = if (name.isEmpty()) "No folder chosen" else listOfNotNull(name, free?.let { "${formatFileSize(it)} free" }).joinToString(" · "),
            lead = { LeadIcon(Icons.Default.Folder) },
            trailing = { RowAction(if (name.isEmpty()) "Choose" else "Change") }
        )
    }
}

/** The word at the end of a row that says what a tap on the row does. */
@Composable
fun RowAction(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

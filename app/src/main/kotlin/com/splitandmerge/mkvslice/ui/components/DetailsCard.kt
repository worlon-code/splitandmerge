package com.splitandmerge.mkvslice.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** How a job is done, as rows of a name and a value. Nothing is shown without rows. */
@Composable
fun DetailsCard(rows: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    if (rows.isEmpty()) return
    AppCard(modifier = modifier, spacing = 2) {
        Text("Details", style = MaterialTheme.typography.titleSmall)
        rows.forEach { (name, value) -> FactRow(name, value) }
    }
}

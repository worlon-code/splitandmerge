package com.splitandmerge.mkvslice.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.Tag
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.ui.star.DEVELOPER_PAGE
import com.splitandmerge.mkvslice.ui.star.openWebPage

private class OtherApp(val name: String, val text: String, val page: String)

private val otherApps = listOf(
    OtherApp("Zip splitter", "Turns a big zip into smaller ones that fit email and chat limits", "$DEVELOPER_PAGE/ZipSplitter"),
    OtherApp("HTML Viewer", "Opens and edits HTML, Markdown, CSV and other text files", "$DEVELOPER_PAGE/HtmlViewer"),
    OtherApp("PDF Manager", "Opens, edits, protects and signs PDFs", "$DEVELOPER_PAGE/passwordpdf-releases")
)

/** Who made the app, and the other apps. Each row opens its page in the browser. */
@Composable
internal fun DeveloperCards() {
    val context = LocalContext.current

    SectionTitle("Developer")
    AppCard(spacing = 0) {
        ListRow(
            "worlon-code",
            subtitle = "github.com/worlon-code",
            lead = { Initial("W") },
            trailing = { Tag("GitHub", Tone.CHOSEN) },
            onClick = { openWebPage(context, DEVELOPER_PAGE) }
        )
    }

    SectionTitle("Other apps")
    AppCard(spacing = 0) {
        otherApps.forEach { app ->
            ListRow(
                app.name,
                subtitle = app.text,
                trailing = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(20.dp)) },
                onClick = { openWebPage(context, app.page) }
            )
        }
    }
}

@Composable
private fun Initial(letter: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clearAndSetSemantics {}
    ) {
        Text(
            letter,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

package com.splitandmerge.mkvslice.ui.settings

import android.content.Intent
import android.net.Uri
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
import timber.log.Timber

private const val PROFILE = "https://github.com/worlon-code"

private class OtherApp(val name: String, val text: String, val page: String)

private val otherApps = listOf(
    OtherApp("Zip splitter", "Turns a big zip into smaller ones that fit email and chat limits", "$PROFILE/ZipSplitter"),
    OtherApp("HTML Viewer", "Opens and edits HTML, Markdown, CSV and other text files", "$PROFILE/HtmlViewer"),
    OtherApp("PDF Manager", "Opens, edits, protects and signs PDFs", "$PROFILE/passwordpdf-releases")
)

/** Who made the app, and the other apps. Each row opens its page in the browser. */
@Composable
internal fun DeveloperCards() {
    val context = LocalContext.current
    val open = { page: String ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page)))
        } catch (e: Exception) {
            Timber.tag("Settings").w(e, "No app opens web pages")
        }
    }

    SectionTitle("Developer")
    AppCard(spacing = 0) {
        ListRow(
            "worlon-code",
            subtitle = "github.com/worlon-code",
            lead = { Initial("W") },
            trailing = { Tag("GitHub", Tone.CHOSEN) },
            onClick = { open(PROFILE) }
        )
    }

    SectionTitle("Other apps")
    AppCard(spacing = 0) {
        otherApps.forEach { app ->
            ListRow(
                app.name,
                subtitle = app.text,
                trailing = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(20.dp)) },
                onClick = { open(app.page) }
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

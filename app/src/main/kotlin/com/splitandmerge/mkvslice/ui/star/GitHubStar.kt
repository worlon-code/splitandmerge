package com.splitandmerge.mkvslice.ui.star

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.SettingsState
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.QuietButton
import timber.log.Timber

internal const val DEVELOPER_PAGE = "https://github.com/worlon-code"
internal const val APP_PAGE = "$DEVELOPER_PAGE/splitandmerge"

internal fun openWebPage(context: Context, page: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page)))
    } catch (e: Exception) {
        Timber.tag("Web").w(e, "No app opens web pages")
    }
}

/**
 * Whether to ask for a star now: once after each update, and never while a job runs or waits.
 * A new installation is asked in the tour instead.
 */
internal fun asksForStar(settings: SettingsState, versionCode: Int, isFirstRun: Boolean, jobs: List<JobStatus>): Boolean =
    !isFirstRun && settings.starAskedVersionCode < versionCode && jobs.none { it == JobStatus.RUNNING || it == JobStatus.QUEUED }

/** The ask in the tour. */
@Composable
internal fun StarCard() {
    val context = LocalContext.current
    AppCard(spacing = 0) {
        ListRow(
            "Like the app? Star it on GitHub",
            subtitle = "It helps other people find it",
            lead = { LeadIcon(Icons.Default.Star) },
            trailing = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(20.dp)) },
            onClick = { openWebPage(context, APP_PAGE) }
        )
    }
}

/** The ask after an update. */
@Composable
internal fun StarDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Do you like Video Splitter?") },
        text = { Text("If you like the app, please star it on GitHub. It helps other people find it.") },
        confirmButton = {
            MainButton("Star on GitHub", {
                onClose()
                openWebPage(context, APP_PAGE)
            })
        },
        dismissButton = { QuietButton("Not now", onClose) }
    )
}

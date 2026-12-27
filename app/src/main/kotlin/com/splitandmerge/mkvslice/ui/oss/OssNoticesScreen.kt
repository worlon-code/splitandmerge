package com.splitandmerge.mkvslice.ui.oss

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.EmptyState
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.StatsCard
import com.splitandmerge.mkvslice.ui.components.shimmer
import timber.log.Timber

/** The libraries the app is built with, and their licences. */
@Composable
fun OssNoticesScreen(onBack: () -> Unit, viewModel: OssNoticesViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    OssNoticesPage(state, onBack, viewModel::retry) { address ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)))
        } catch (e: Exception) {
            Timber.tag("Licences").w(e, "No app opens web pages")
        }
    }
}

@Composable
internal fun OssNoticesPage(state: OssNoticesUiState, onBack: () -> Unit, onRetry: () -> Unit, onOpen: (String) -> Unit) {
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS
    Scaffold(topBar = { AppTopBar(if (isBlocks) "Licences" else "Open source licences", onBack = onBack) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            val error = state.error
            when {
                state.isLoading -> WaitingRows()
                error != null -> EmptyState(Icons.Default.ErrorOutline, "The list could not be loaded", error) {
                    SideButton("Try again", onRetry)
                }
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    modifier = Modifier.widthIn(max = 720.dp)
                ) {
                    item {
                        if (isBlocks) StatsCard(listOf("${state.notices.size}" to "libraries", "${state.notices.count(::isGpl)}" to "GPL"))
                        Text(
                            "These libraries make the app possible. A tap opens the licence in your browser.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    items(state.notices) { notice ->
                        AppCard(onClick = { onOpen(notice.licenseTextOrUrl) }, padding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
                            ListRow(
                                notice.name,
                                subtitle = "${notice.publisher} · ${notice.license}",
                                trailing = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open licence") }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** LGPL is another licence, with fewer duties than the GPL. */
internal fun isGpl(notice: LicenseNotice): Boolean = notice.license.startsWith("GPL") || notice.license.startsWith("AGPL")

@Composable
private fun WaitingRows() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(max = 720.dp).padding(horizontal = 16.dp)) {
        repeat(5) { Box(Modifier.fillMaxWidth().height(64.dp).clip(MaterialTheme.shapes.large).shimmer()) }
    }
}

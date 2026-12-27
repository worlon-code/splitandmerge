package com.splitandmerge.mkvslice.ui.result

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.EmptyState
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.components.Tone

/** What came out of a job. On a tablet the [list] and the buttons are in a pane on the right. */
@Composable
internal fun ResultPage(
    isTablet: Boolean,
    padding: PaddingValues,
    summary: @Composable ColumnScope.() -> Unit,
    list: @Composable ColumnScope.() -> Unit,
    buttons: @Composable ColumnScope.() -> Unit
) {
    if (!isTablet) {
        PageWithButton(modifier = Modifier.padding(padding), button = buttons) {
            summary()
            list()
        }
        return
    }
    Row(modifier = Modifier.fillMaxSize().padding(padding)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1.2f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            content = summary
        )
        SidePane(Modifier.weight(1f)) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                content = list
            )
            Column(modifier = Modifier.padding(top = 8.dp), content = buttons)
        }
    }
}

@Composable
internal fun DoneCard(title: String, text: String) {
    AppCard(tone = Tone.MAIN) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
internal fun ResultLoading(padding: PaddingValues) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(padding)) { CircularProgressIndicator() }
}

@Composable
internal fun ResultError(padding: PaddingValues, reason: String, onNavigateHome: () -> Unit) {
    PageWithButton(
        modifier = Modifier.padding(padding),
        button = { SideButton("Back to Home", onNavigateHome, Modifier.fillMaxWidth()) }
    ) {
        EmptyState(Icons.Default.ErrorOutline, "Can't show this result", reason)
    }
}

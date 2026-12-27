package com.splitandmerge.mkvslice.ui.help

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.PieceBlocks
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.progress.PieceState
import kotlinx.coroutines.launch

/** Short guides to everything the app does. */
@Composable
fun HelpScreen(onBack: () -> Unit) {
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600
    val isAmber = LocalAppLook.current == AppLook.AMBER
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val topic = helpTopics[chosen]

    Scaffold(topBar = { AppTopBar(if (isAmber) "Help" else "How to use", onBack = onBack) }) { padding ->
        val page = Modifier.fillMaxSize().padding(padding)
        when {
            isTablet -> Row(page) {
                val part = Arrangement.spacedBy(8.dp)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp), part) {
                    if (isAmber) {
                        TopicChips(chosen) { chosen = it }
                        CutsPicture(topic)
                        Picture(topic)
                    } else {
                        TopicList { chosen = it }
                    }
                }
                SidePane(modifier = Modifier.weight(1f)) {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), part) {
                        Steps(topic)
                        if (!isAmber) Picture(topic)
                    }
                }
            }
            isAmber -> PageWithButton(modifier = page, button = {}) {
                TopicChips(chosen) { chosen = it }
                CutsPicture(topic)
                Steps(topic)
                Picture(topic)
            }
            else -> {
                val scroll = rememberScrollState()
                val scope = rememberCoroutineScope()
                var guideTop by rememberSaveable { mutableIntStateOf(0) }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = page.verticalScroll(scroll).padding(horizontal = 16.dp).padding(bottom = 16.dp)
                ) {
                    TopicList {
                        chosen = it
                        // The guide is below the list, where a small phone doesn't show it
                        scope.launch { scroll.animateScrollTo(guideTop) }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.onGloballyPositioned { guideTop = it.positionInParent().y.toInt() }
                    ) {
                        Steps(topic)
                        Picture(topic)
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicList(onSelect: (Int) -> Unit) {
    AppCard(spacing = 0) {
        helpTopics.forEachIndexed { index, topic ->
            ListRow(
                topic.title,
                subtitle = "${topic.steps.size} steps",
                lead = { LeadIcon(topic.icon) },
                trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                onClick = { onSelect(index) }
            )
        }
    }
}

@Composable
private fun TopicChips(chosen: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        helpTopics.forEachIndexed { index, topic ->
            FilterChip(selected = index == chosen, onClick = { onSelect(index) }, label = { Text(topic.shortTitle) })
        }
    }
}

@Composable
private fun Steps(topic: HelpTopic) {
    AppCard(spacing = 8) {
        Text(topic.title, style = MaterialTheme.typography.titleMedium)
        topic.steps.forEachIndexed { index, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${index + 1}.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                Text(step, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** What a split does, as the second look draws it everywhere. */
@Composable
private fun CutsPicture(topic: HelpTopic) {
    if (topic !== helpTopics.first()) return
    AppCard {
        Text("Where cuts land", style = MaterialTheme.typography.bodySmall)
        PieceBlocks(listOf("1", "2", "3").map { it to PieceState.DONE })
    }
}

@Composable
private fun Picture(topic: HelpTopic) {
    val picture = topic.picture ?: return
    Image(
        painter = painterResource(picture),
        contentDescription = "Picture: ${topic.title}",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(MaterialTheme.shapes.medium)
    )
}

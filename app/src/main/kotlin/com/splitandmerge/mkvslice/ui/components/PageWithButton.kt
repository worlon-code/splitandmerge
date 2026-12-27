package com.splitandmerge.mkvslice.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A page that scrolls above [button], which stays in view. On a phone held sideways there is hardly any
 * room for both, so the button then comes after the page.
 */
@Composable
fun PageWithButton(
    modifier: Modifier = Modifier,
    margin: Dp = 16.dp,
    button: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isShort = maxHeight < SHORT_SCREEN
        Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = margin)
                    .padding(bottom = 16.dp)
            ) {
                content()
                if (isShort) button()
            }
            if (!isShort) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = margin).padding(top = 8.dp, bottom = margin),
                    content = button
                )
            }
        }
    }
}

/** The same page for a long list, of which only the rows in view are made. */
@Composable
fun ListWithButton(
    modifier: Modifier = Modifier,
    margin: Dp = 16.dp,
    spacing: Dp = 8.dp,
    button: @Composable ColumnScope.() -> Unit,
    list: LazyListScope.() -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isShort = maxHeight < SHORT_SCREEN
        val buttons: @Composable (Modifier) -> Unit = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = it.fillMaxWidth(),
                content = button
            )
        }
        Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(spacing),
                contentPadding = PaddingValues(start = margin, end = margin, bottom = 16.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                list()
                if (isShort) item { buttons(Modifier) }
            }
            if (!isShort) buttons(Modifier.padding(horizontal = margin).padding(top = 8.dp, bottom = margin))
        }
    }
}

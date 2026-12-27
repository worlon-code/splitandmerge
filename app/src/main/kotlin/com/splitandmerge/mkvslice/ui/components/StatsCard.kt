package com.splitandmerge.mkvslice.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.ui.progress.PieceState

// The second look tells a job as a card of figures above a row of blocks, one for each part.

/** Figures beside each other, each with a word below it. */
@Composable
fun StatsCard(stats: List<Pair<String, String>>, modifier: Modifier = Modifier, below: @Composable ColumnScope.() -> Unit = {}) {
    AppCard(modifier = modifier, tone = Tone.MAIN, spacing = 12) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            stats.forEach { (figure, word) ->
                Column(modifier = Modifier.weight(1f)) {
                    Text(figure, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(word, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        below()
    }
}

/**
 * A row of blocks that fill up: finished ones are full, the one being made has moving stripes. With
 * [weights] they are as wide as the parts are large.
 */
@Composable
fun PieceBlocks(blocks: List<Pair<String, PieceState>>, modifier: Modifier = Modifier, weights: List<Float> = emptyList()) {
    // With many parts there is no room for their numbers
    val hasLabels = blocks.size <= 12
    Row(horizontalArrangement = Arrangement.spacedBy(if (hasLabels) 3.dp else 1.dp), modifier = modifier.fillMaxWidth()) {
        // A small part still has room for its number
        val least = (weights.maxOrNull() ?: 1f).coerceAtLeast(1f) * 0.15f
        blocks.forEachIndexed { index, (label, state) ->
            Block(if (hasLabels) label else "", state, Modifier.weight((weights.getOrNull(index) ?: 1f).coerceAtLeast(least)))
        }
    }
}

@Composable
private fun Block(label: String, state: PieceState, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val (back, front) = when (state) {
        PieceState.DONE -> colors.primary to colors.onPrimary
        PieceState.FAILED -> colors.error to colors.onError
        PieceState.WAITING, PieceState.RUNNING -> colors.background to colors.onSurfaceVariant
    }
    Box(contentAlignment = Alignment.Center, modifier = modifier.height(34.dp).clip(MaterialTheme.shapes.extraSmall).background(back)) {
        // The stripes are the word for "now", so this block has no number
        if (state == PieceState.RUNNING) Stripes(Modifier.matchParentSize()) else Text(label, color = front, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun Stripes(modifier: Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val shift by rememberInfiniteTransition(label = "stripes").animateFloat(
        initialValue = 0f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "shift"
    )
    Canvas(modifier) {
        val step = 14.dp.toPx()
        var x = -size.height - step + shift * step
        while (x < size.width) {
            drawLine(color, Offset(x, size.height + 4), Offset(x + size.height + 8, -4f), strokeWidth = step * 0.36f)
            x += step
        }
    }
}

/** Marks along the length of a video, with a bright one that goes over them while the app reads it. */
@Composable
fun ReadingMarks(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val at by rememberInfiniteTransition(label = "marks").animateFloat(
        initialValue = 0f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "at"
    )
    Canvas(modifier.fillMaxWidth().height(24.dp)) {
        val count = 32
        for (mark in 0..count) {
            val x = 1.dp.toPx() + (size.width - 2.dp.toPx()) * mark / count
            val near = 1f - (kotlin.math.abs(mark / count.toFloat() - at) * 8f).coerceAtMost(1f)
            drawLine(color.copy(alpha = 0.55f + 0.45f * near), Offset(x, size.height * (0.3f - 0.3f * near)), Offset(x, size.height), strokeWidth = 2.dp.toPx())
        }
    }
}

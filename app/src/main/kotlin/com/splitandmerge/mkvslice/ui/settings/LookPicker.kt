package com.splitandmerge.mkvslice.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalIsDark
import com.splitandmerge.mkvslice.theme.colorSchemeFor

private val AppLook.title get() = if (this == AppLook.CLASSIC) "Classic" else "Blocks"
private val AppLook.hint get() = if (this == AppLook.CLASSIC) "Progress as a ring" else "Progress as numbered blocks"

/** The two designs beside each other, each as a small drawing of itself in the chosen [color]. */
@Composable
internal fun LookPicker(selected: AppLook, color: Int?, onSelect: (AppLook) -> Unit) {
    val isDark = LocalIsDark.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup()
    ) {
        AppLook.entries.forEach { look ->
            val isSelected = look == selected
            val colors = MaterialTheme.colorScheme
            val shape = MaterialTheme.shapes.medium
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(shape)
                    .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.primary else colors.outline, shape)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(look) }
                    .padding(8.dp)
            ) {
                SmallPage(look, remember(look, isDark, color) { colorSchemeFor(look, isDark, color) })
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RadioButton(selected = isSelected, onClick = null)
                    Text(look.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                }
                Text(look.hint, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

/** A running job, small: a ring in the first design, blocks that fill up in the second. */
@Composable
internal fun SmallPage(look: AppLook, colors: ColorScheme, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.small
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.background)
            .border(1.dp, colors.outlineVariant, shape)
            .padding(8.dp)
    ) {
        if (look == AppLook.CLASSIC) {
            Canvas(Modifier.size(34.dp)) {
                val line = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
                val edge = line.width / 2
                val inner = Size(size.width - line.width, size.height - line.width)
                drawArc(colors.surfaceContainerHighest, 0f, 360f, useCenter = false, Offset(edge, edge), inner, style = line)
                drawArc(colors.primary, -90f, 240f, useCenter = false, Offset(edge, edge), inner, style = line)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(colors.primary, colors.primary, colors.primaryContainer, colors.surfaceContainerHighest).forEach { Bar(it, Modifier.weight(1f), 34) }
            }
        }
        Bar(colors.surfaceContainerHighest, Modifier.fillMaxWidth(), 7)
        Bar(colors.primary, Modifier.fillMaxWidth(), 9)
    }
}

@Composable
private fun Bar(color: Color, modifier: Modifier, height: Int) =
    Box(modifier.height(height.dp).clip(MaterialTheme.shapes.extraSmall).background(color))

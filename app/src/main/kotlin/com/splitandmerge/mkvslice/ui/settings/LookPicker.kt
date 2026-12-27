package com.splitandmerge.mkvslice.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.colorSchemeFor

private val AppLook.title get() = if (this == AppLook.TEAL) "Teal" else "Amber"
private val AppLook.hint get() = if (this == AppLook.TEAL) "Default" else "Timeline style"

/** The two looks of the app beside each other, each as a small drawing of itself. */
@Composable
internal fun LookPicker(selected: AppLook, onSelect: (AppLook) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().selectableGroup()) {
        AppLook.entries.forEach { look ->
            val isSelected = look == selected
            val colors = MaterialTheme.colorScheme
            val shape = MaterialTheme.shapes.medium
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.primary else colors.outline, shape)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(look) }
                    .padding(8.dp)
            ) {
                SmallPage(look)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RadioButton(selected = isSelected, onClick = null)
                    Text(look.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                }
                Text(look.hint, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SmallPage(look: AppLook) {
    // Each look as it shows best, whatever the phone is set to now
    val colors = colorSchemeFor(look, isDark = look == AppLook.AMBER)
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(colors.background).padding(8.dp)
    ) {
        val bars = listOf(
            colors.primary to if (look == AppLook.TEAL) 0.6f else 1f,
            colors.primaryContainer.takeIf { look == AppLook.TEAL } to 1f,
            colors.primaryContainer.takeIf { look == AppLook.TEAL } to 1f
        )
        bars.forEach { (color, width) ->
            Box(
                modifier = Modifier
                    .fillMaxWidth(width)
                    .height(9.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(color ?: colors.surfaceContainerHighest)
            )
        }
    }
}

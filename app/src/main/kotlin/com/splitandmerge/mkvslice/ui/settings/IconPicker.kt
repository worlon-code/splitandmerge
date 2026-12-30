package com.splitandmerge.mkvslice.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.data.settings.IconDesign
import com.splitandmerge.mkvslice.data.settings.SettingsState
import com.splitandmerge.mkvslice.platform.icon.LauncherIcon
import com.splitandmerge.mkvslice.platform.icon.drawing
import com.splitandmerge.mkvslice.platform.icon.ground
import com.splitandmerge.mkvslice.theme.AppColor

private val IconDesign.title get() = if (this == IconDesign.FILM) "Split film" else "Fanned cards"

/** The two app icons, each drawn as the home screen will show it with this design and colour. */
@Composable
internal fun IconPicker(selected: IconDesign, look: AppLook, color: Int?, onSelect: (IconDesign) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().selectableGroup()) {
            IconDesign.entries.forEach { design ->
                val isSelected = design == selected
                val colors = MaterialTheme.colorScheme
                val shape = MaterialTheme.shapes.medium
                val icon = LauncherIcon.of(SettingsState(look = look, color = color, iconDesign = design))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.primary else colors.outline, shape)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(design) }
                        .padding(8.dp)
                ) {
                    // A home screen shows the middle 72 of the icon's 108
                    Box(Modifier.size(56.dp).clip(CircleShape).background(Color(icon.ground)), contentAlignment = Alignment.Center) {
                        Image(painterResource(icon.drawing), contentDescription = null, modifier = Modifier.requiredSize(84.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RadioButton(selected = isSelected, onClick = null)
                        Text(design.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }
        val isOwnColor = color != null && AppColor.entries.none { it.seed == color }
        Text(
            "Follows your design and colour, and changes after you leave the app." +
                if (isOwnColor) " For a colour of your own it takes the closest ready one." else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

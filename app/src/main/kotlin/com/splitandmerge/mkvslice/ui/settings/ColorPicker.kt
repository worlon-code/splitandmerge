package com.splitandmerge.mkvslice.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.AppColor
import com.splitandmerge.mkvslice.theme.codeOfColor
import com.splitandmerge.mkvslice.theme.colorFromCode
import com.splitandmerge.mkvslice.theme.colorSchemeFor
import com.splitandmerge.mkvslice.theme.ownColor

private val rainbow = (0..360 step 45).map { Color.hsv(it.toFloat(), 0.75f, MIXED_BRIGHTNESS) }
private const val MIXED_BRIGHTNESS = 0.82f

/** The ready colours, and one that you mix yourself. It is the same choice in both designs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColorPicker(look: AppLook, color: Int?, onSelect: (Int) -> Unit) {
    val selected = color ?: look.ownColor.seed
    val ready = AppColor.entries.find { it.seed == selected }
    var isMixing by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            ready?.label ?: "Your own, ${codeOfColor(selected)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(modifier = Modifier.fillMaxWidth().selectableGroup()) {
            AppColor.entries.forEach { choice ->
                Dot(choice.label, SolidColor(Color(choice.seed)), choice == ready, tickOn(choice.seed)) { onSelect(choice.seed) }
            }
            val isOwn = ready == null
            Dot(
                "Mix your own colour",
                if (isOwn) SolidColor(Color(selected)) else Brush.sweepGradient(rainbow),
                isOwn,
                tickOn(selected),
                iconWhenNotChosen = Icons.Default.Colorize
            ) { isMixing = true }
        }
    }

    if (isMixing) {
        MixDialog(
            look = look,
            start = selected,
            onUse = {
                onSelect(it)
                isMixing = false
            },
            onDismiss = { isMixing = false }
        )
    }
}

private fun tickOn(color: Int): Color = if (Color(color).luminance() > 0.35f) Color.Black else Color.White

@Composable
private fun Dot(
    name: String,
    fill: Brush,
    isSelected: Boolean,
    tick: Color,
    iconWhenNotChosen: ImageVector? = null,
    onClick: () -> Unit
) {
    val icon = if (isSelected) Icons.Default.Check else iconWhenNotChosen
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .then(if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
            .padding(6.dp)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = if (isSelected) tick else Color.White, modifier = Modifier.size(20.dp))
    }
}

/** Any colour, by two sliders or by its code, with the design in it beside them. */
@Composable
private fun MixDialog(look: AppLook, start: Int, onUse: (Int) -> Unit, onDismiss: () -> Unit) {
    val first = remember(start) { hueAndStrength(start) }
    var hue by rememberSaveable { mutableFloatStateOf(first.first) }
    var strength by rememberSaveable { mutableFloatStateOf(first.second) }
    var code by rememberSaveable { mutableStateOf(codeOfColor(start)) }
    val color = colorFromCode(code)

    fun mix() {
        code = codeOfColor(Color.hsv(hue, strength, MIXED_BRIGHTNESS).toArgb())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your own colour") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false, true).forEach { isDark ->
                        val colors = remember(look, isDark, color) { colorSchemeFor(look, isDark, color ?: start) }
                        SmallPage(look, colors, Modifier.weight(1f))
                    }
                }
                MixSlider("Colour", hue, 360f, rainbow) {
                    hue = it
                    mix()
                }
                MixSlider("Strength", strength, 1f, listOf(0f, 1f).map { Color.hsv(hue, it, MIXED_BRIGHTNESS) }) {
                    strength = it
                    mix()
                }
                OutlinedTextField(
                    value = code,
                    onValueChange = { typed ->
                        code = typed
                        colorFromCode(typed)?.let {
                            val (newHue, newStrength) = hueAndStrength(it)
                            hue = newHue
                            strength = newStrength
                        }
                    },
                    label = { Text("Colour code") },
                    isError = color == null,
                    supportingText = { Text(if (color == null) "Type a code like #1A5FD0." else "Made lighter or darker where needed, so words stay easy to read.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = { color?.let(onUse) }, enabled = color != null) { Text("Use this colour") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MixSlider(name: String, value: Float, most: Float, track: List<Color>, onChange: (Float) -> Unit) {
    Column {
        Text(name, style = MaterialTheme.typography.bodySmall)
        Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(12.dp).clip(CircleShape).background(Brush.horizontalGradient(track)))
        Slider(value, onChange, valueRange = 0f..most, modifier = Modifier.semantics { contentDescription = name })
    }
}

private fun hueAndStrength(color: Int): Pair<Float, Float> {
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) }
    return hsv[0] to hsv[1]
}

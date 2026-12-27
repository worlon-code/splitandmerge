package com.splitandmerge.mkvslice.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** How many parts a normal split can make. */
val SPLIT_PARTS = 2..50

/**
 * The number of parts, with a button to each side and a number that can be typed over.
 * [onChange] gets 0 while the typed text is no number in [range].
 */
@Composable
fun PartsStepper(parts: Int, range: IntRange, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf(if (parts > 0) parts.toString() else "") }
    val focus = LocalFocusManager.current
    fun read(typed: String) = typed.toIntOrNull()?.takeIf { it in range } ?: 0

    LaunchedEffect(parts, range) {
        if (parts > 0) {
            if (read(text) != parts) text = parts.toString()
        } else if (read(text) > 0) {
            // The range has changed, and what stands there fits into it now
            onChange(read(text))
        }
    }
    val isValid = read(text) > 0

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(vertical = 6.dp)
        ) {
            StepButton(isMore = false, enabled = parts > range.first) { onChange((parts - 1).coerceIn(range)) }
            BasicTextField(
                value = text,
                onValueChange = { typed ->
                    text = typed.filter(Char::isDigit).take(5)
                    onChange(read(text))
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = if (isValid) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.error
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier.width(112.dp).semantics { contentDescription = "Number of parts" }
            )
            StepButton(isMore = true, enabled = parts < range.last) { onChange((parts + 1).coerceIn(range)) }
        }
        Text(
            text = if (isValid) "parts, tap to type" else "Type a number from ${range.first} to ${range.last}",
            style = MaterialTheme.typography.bodySmall,
            color = if (isValid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun StepButton(isMore: Boolean, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(
            if (isMore) Icons.Default.Add else Icons.Default.Remove,
            contentDescription = if (isMore) "More parts" else "Fewer parts"
        )
    }
}

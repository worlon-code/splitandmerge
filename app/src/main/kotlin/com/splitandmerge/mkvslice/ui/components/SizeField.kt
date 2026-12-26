package com.splitandmerge.mkvslice.ui.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.input.KeyboardType
import com.splitandmerge.mkvslice.util.format.parseSizeInput
import com.splitandmerge.mkvslice.util.format.sizeInputText

/**
 * A box for a size in GB. It keeps the text as it was typed, so that "1." can become "1.5".
 * [onSizeChange] gets null while the text is no size.
 */
@Composable
fun SizeField(
    sizeGb: Float,
    onSizeChange: (Float?) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    shape: Shape = OutlinedTextFieldDefaults.shape
) {
    var text by rememberSaveable { mutableStateOf(sizeInputText(sizeGb)) }
    var isFocused by remember { mutableStateOf(false) }

    // A saved size can arrive after the box is shown, but it never replaces what is being typed
    LaunchedEffect(sizeGb) {
        if (!isFocused && sizeGb > 0f) text = sizeInputText(sizeGb)
    }

    val isValid = parseSizeInput(text) != null
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            onSizeChange(parseSizeInput(it))
        },
        label = { Text(label) },
        isError = !isValid,
        supportingText = if (isValid) null else { { Text("Type a size above 0, such as 1.5") } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = shape,
        modifier = modifier.onFocusChanged { isFocused = it.isFocused }
    )
}

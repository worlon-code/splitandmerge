package com.splitandmerge.mkvslice.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** How many parts to make, from 2 to 50. */
@Composable
fun PartsSlider(parts: Int, onPartsChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text("Number of Parts: $parts", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Slider(
            value = parts.toFloat(),
            // The place for 7 can come as 6.9999995, so cutting off the decimals would give 6
            onValueChange = { onPartsChange(it.roundToInt()) },
            valueRange = 2f..50f,
            steps = 47,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

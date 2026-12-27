package com.splitandmerge.mkvslice.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun style(size: Double, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = 0.1.sp
)

val Typography = Typography(
    // The big number of a stepper or a progress ring
    displaySmall = style(34.0, 40, FontWeight.SemiBold),
    headlineSmall = style(24.0, 30),
    // The title of a page
    titleLarge = style(22.0, 28),
    titleMedium = style(16.0, 22, FontWeight.Medium),
    // The words above a group
    titleSmall = style(14.0, 20, FontWeight.SemiBold),
    bodyLarge = style(16.0, 22),
    bodyMedium = style(14.0, 20),
    bodySmall = style(12.5, 17),
    // Buttons
    labelLarge = style(14.0, 20, FontWeight.SemiBold),
    // Chips
    labelMedium = style(12.0, 16, FontWeight.Medium),
    labelSmall = style(11.0, 15, FontWeight.Medium)
)

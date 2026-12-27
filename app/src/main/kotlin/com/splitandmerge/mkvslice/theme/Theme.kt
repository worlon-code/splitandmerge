package com.splitandmerge.mkvslice.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.splitandmerge.mkvslice.data.settings.AppLook

/** The design that was chosen in Settings, for the places where the two differ. */
val LocalAppLook = staticCompositionLocalOf { AppLook.CLASSIC }

/** Whether the screen is dark now. On black, cards get a thin edge to be seen. */
val LocalIsDark = staticCompositionLocalOf { false }

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun VideoSplitterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    look: AppLook = AppLook.CLASSIC,
    color: Int? = null,
    content: @Composable () -> Unit
) {
    val colorScheme = remember(look, darkTheme, color) { colorSchemeFor(look, darkTheme, color) }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalAppLook provides look, LocalIsDark provides darkTheme) {
        MaterialTheme(colorScheme = colorScheme, typography = Typography, shapes = AppShapes, content = content)
    }
}

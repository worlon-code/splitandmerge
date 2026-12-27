package com.splitandmerge.mkvslice.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.splitandmerge.mkvslice.data.settings.AppLook

/**
 * The colours of the app in light or dark. The screens only use the names of the Material colour scheme,
 * so another colour is another set of these.
 */
internal data class Palette(
    val background: Long,
    /** Cards. */
    val card: Long,
    /** What stands on a card, such as the square behind an icon. */
    val cardStrong: Long,
    val text: Long,
    val textMuted: Long,
    /** Thin lines between rows and around cards. */
    val line: Long,
    /** The edge of a box to type in. */
    val edge: Long,
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    /** What is chosen, or done. */
    val chosen: Long,
    val onChosen: Long,
    val error: Long,
    val onError: Long,
    val errorContainer: Long,
    val onErrorContainer: Long,
    val warning: Long,
    val warningContainer: Long,
    val onWarningContainer: Long
)

internal val TealLight = Palette(
    background = 0xFFF7FAF8, card = 0xFFEEF3F1, cardStrong = 0xFFE4EBE8,
    text = 0xFF161D1B, textMuted = 0xFF4A5754, line = 0xFFC3CDCA, edge = 0xFF6F7977,
    primary = 0xFF006B5F, onPrimary = 0xFFFFFFFF, primaryContainer = 0xFF9FF2E2, onPrimaryContainer = 0xFF00201C,
    chosen = 0xFFCDE8E1, onChosen = 0xFF06201C,
    error = 0xFFBA1A1A, onError = 0xFFFFFFFF, errorContainer = 0xFFFFDAD6, onErrorContainer = 0xFF410002,
    warning = 0xFF7A5900, warningContainer = 0xFFFFDFA6, onWarningContainer = 0xFF271900
)

internal val TealDark = Palette(
    background = 0xFF000000, card = 0xFF121917, cardStrong = 0xFF1D2623,
    text = 0xFFE0E8E5, textMuted = 0xFFA9B6B2, line = 0xFF3A4643, edge = 0xFF889390,
    primary = 0xFF7FD8C8, onPrimary = 0xFF003730, primaryContainer = 0xFF005047, onPrimaryContainer = 0xFF9FF2E2,
    chosen = 0xFF24403A, onChosen = 0xFFCDE8E1,
    error = 0xFFFFB4AB, onError = 0xFF690005, errorContainer = 0xFF5C1512, onErrorContainer = 0xFFFFDAD6,
    warning = 0xFFF5BF48, warningContainer = 0xFF574300, onWarningContainer = 0xFFFFDFA6
)

internal val AmberLight = Palette(
    background = 0xFFFAF9F6, card = 0xFFF0EDE6, cardStrong = 0xFFE6E1D6,
    text = 0xFF1D1B16, textMuted = 0xFF5C574A, line = 0xFFCFC8B8, edge = 0xFF7F7768,
    primary = 0xFF7A5900, onPrimary = 0xFFFFFFFF, primaryContainer = 0xFFFFDF9E, onPrimaryContainer = 0xFF261A00,
    chosen = 0xFFFFDF9E, onChosen = 0xFF261A00,
    error = 0xFFBA1A1A, onError = 0xFFFFFFFF, errorContainer = 0xFFFFDAD6, onErrorContainer = 0xFF410002,
    warning = 0xFF8C4A00, warningContainer = 0xFFFFDCC2, onWarningContainer = 0xFF2E1500
)

internal val AmberDark = Palette(
    background = 0xFF000000, card = 0xFF1A1C1F, cardStrong = 0xFF25282C,
    text = 0xFFE8E6E1, textMuted = 0xFFAAA79F, line = 0xFF3D4046, edge = 0xFF99958A,
    primary = 0xFFF5BF48, onPrimary = 0xFF402D00, primaryContainer = 0xFF5C4200, onPrimaryContainer = 0xFFFFDF9E,
    chosen = 0xFF4D3C12, onChosen = 0xFFFFDF9E,
    error = 0xFFFFB4AB, onError = 0xFF690005, errorContainer = 0xFF5C1512, onErrorContainer = 0xFFFFDAD6,
    warning = 0xFFFFB77C, warningContainer = 0xFF6A3B00, onWarningContainer = 0xFFFFDCC2
)

internal fun Palette.scheme(isDark: Boolean): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = Color(primary),
        onPrimary = Color(onPrimary),
        primaryContainer = Color(primaryContainer),
        onPrimaryContainer = Color(onPrimaryContainer),
        inversePrimary = Color(primaryContainer),
        secondary = Color(primary),
        onSecondary = Color(onPrimary),
        secondaryContainer = Color(chosen),
        onSecondaryContainer = Color(onChosen),
        // A warning is this app's third colour
        tertiary = Color(warning),
        onTertiary = Color(background),
        tertiaryContainer = Color(warningContainer),
        onTertiaryContainer = Color(onWarningContainer),
        background = Color(background),
        onBackground = Color(text),
        surface = Color(background),
        onSurface = Color(text),
        surfaceVariant = Color(card),
        onSurfaceVariant = Color(textMuted),
        surfaceTint = Color(primary),
        inverseSurface = Color(text),
        inverseOnSurface = Color(background),
        outline = Color(edge),
        outlineVariant = Color(line),
        error = Color(error),
        onError = Color(onError),
        errorContainer = Color(errorContainer),
        onErrorContainer = Color(onErrorContainer),
        surfaceBright = Color(background),
        surfaceDim = Color(cardStrong),
        surfaceContainerLowest = Color(background),
        surfaceContainerLow = Color(card),
        surfaceContainer = Color(card),
        surfaceContainerHigh = Color(card),
        surfaceContainerHighest = Color(cardStrong)
    )
}

/** Each design in the colour it was drawn in. */
private val drawn = mapOf(
    (AppLook.CLASSIC to false) to TealLight.scheme(isDark = false),
    (AppLook.CLASSIC to true) to TealDark.scheme(isDark = true),
    (AppLook.BLOCKS to false) to AmberLight.scheme(isDark = false),
    (AppLook.BLOCKS to true) to AmberDark.scheme(isDark = true)
)

/** The colours of a design in the chosen [color], or in its own one when nothing was chosen. */
fun colorSchemeFor(look: AppLook, isDark: Boolean, color: Int? = null): ColorScheme =
    if (color == null || color == look.ownColor.seed) drawn.getValue(look to isDark) else paletteOf(look, color, isDark).scheme(isDark)

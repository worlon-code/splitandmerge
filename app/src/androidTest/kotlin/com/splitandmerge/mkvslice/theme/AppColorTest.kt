package com.splitandmerge.mkvslice.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.splitandmerge.mkvslice.data.settings.AppLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Runs on a device, because Android mixes the shades. */
class AppColorTest {

    private val awkward = listOf(0xFFFFFF00, 0xFFFFCC00, 0xFF000000, 0xFFFFFFFF, 0xFF00FF00, 0xFFFF0000, 0xFF0000FF, 0xFF00FFFF, 0xFF1A0033)
    private val around = (0 until 360 step 15).flatMap { hue -> listOf(0.3f, 0.7f, 1f).map { Color.hsv(hue.toFloat(), it, 0.8f) } }
    private val seeds = AppColor.entries.map { it.seed } + awkward.map { it.toInt() } +
        around.map { android.graphics.Color.argb(1f, it.red, it.green, it.blue) }

    private fun forEveryScheme(check: (name: String, colors: ColorScheme) -> Unit) {
        for (look in AppLook.entries) for (isDark in listOf(false, true)) for (seed in seeds) {
            check("$look ${if (isDark) "dark" else "light"} ${codeOfColor(seed)}", colorSchemeFor(look, isDark, seed))
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Test
    fun wordsCanBeReadInEveryColour() = forEveryScheme { name, c ->
        val pages = listOf(c.background, c.surfaceVariant, c.surfaceContainerHighest)
        val pairs = pages.flatMap { listOf(c.onSurface to it, c.onSurfaceVariant to it) } + pages.take(2).flatMap { listOf(c.primary to it, c.error to it, c.tertiary to it) } +
            listOf(
                c.onPrimary to c.primary, c.onPrimaryContainer to c.primaryContainer, c.onSecondaryContainer to c.secondaryContainer,
                c.onTertiaryContainer to c.tertiaryContainer, c.onErrorContainer to c.errorContainer, c.onError to c.error
            )
        pairs.forEachIndexed { i, (words, page) ->
            assertTrue("$name, pair $i: ${contrast(words, page)}", contrast(words, page) >= 4.5f)
        }
    }

    @Test
    fun edgesCanBeSeenInEveryColour() = forEveryScheme { name, c ->
        assertTrue("$name: ${contrast(c.outline, c.background)}", contrast(c.outline, c.background) >= 3f)
    }

    @Test
    fun anErrorNeverLooksLikeTheChosenColour() = forEveryScheme { name, c ->
        val apart = abs(c.primaryContainer.red - c.errorContainer.red) + abs(c.primaryContainer.green - c.errorContainer.green) +
            abs(c.primaryContainer.blue - c.errorContainer.blue)
        assertTrue("$name: $apart", apart >= 0.08f)
    }

    @Test
    fun aWarningIsNotTheColourOfAnAmberScreen() {
        for (look in AppLook.entries) for (isDark in listOf(false, true)) {
            val colors = colorSchemeFor(look, isDark, AppColor.AMBER.seed)
            assertNotEquals(colors.primary, colors.tertiary)
        }
    }

    @Test
    fun eachDesignKeepsTheColourItWasDrawnIn() {
        assertEquals(colorSchemeFor(AppLook.CLASSIC, false).primary, colorSchemeFor(AppLook.CLASSIC, false, AppColor.TEAL.seed).primary)
        assertEquals(Color(0xFF006B5F), colorSchemeFor(AppLook.CLASSIC, false).primary)
        assertEquals(Color(0xFFF5BF48), colorSchemeFor(AppLook.BLOCKS, true).primary)
    }
}

package com.splitandmerge.mkvslice.theme

import androidx.core.graphics.ColorUtils
import com.splitandmerge.mkvslice.data.settings.AppLook

/** The ready colours. Red is left out, because it is the colour of what went wrong. Any colour can still be typed or mixed. */
enum class AppColor(val label: String, val seed: Int) {
    BLUE("Blue", 0xFF1A5FD0.toInt()),
    TEAL("Teal", 0xFF006B5F.toInt()),
    GREEN("Green", 0xFF2E7D32.toInt()),
    AMBER("Amber", 0xFF9A7000.toInt()),
    ORANGE("Orange", 0xFFB3520A.toInt()),
    PINK("Pink", 0xFFB8338F.toInt()),
    PURPLE("Purple", 0xFF6B4FC8.toInt()),
    GREY("Grey", 0xFF5F6368.toInt())
}

/** The colour a design was drawn in, and has until another one is chosen. */
val AppLook.ownColor: AppColor get() = if (this == AppLook.CLASSIC) AppColor.TEAL else AppColor.AMBER

/** The ready colour that looks most like [color]: the grey one for a colour with hardly any, else the closest hue. */
fun nearestAppColor(color: Int): AppColor {
    AppColor.entries.find { it.seed == color }?.let { return it }
    val red = (color shr 16) and 0xFF
    val green = (color shr 8) and 0xFF
    val blue = color and 0xFF
    val most = maxOf(red, green, blue)
    val spread = most - minOf(red, green, blue)
    // Black, white and greys, and shades so close to them that the hue can't be seen
    if (most < 40 || spread * 100 < most * 18) return AppColor.GREY

    fun hueOf(r: Int, g: Int, b: Int): Float {
        val top = maxOf(r, g, b)
        val width = (top - minOf(r, g, b)).toFloat()
        val sixth = when (top) {
            r -> ((g - b) / width).mod(6f)
            g -> (b - r) / width + 2f
            else -> (r - g) / width + 4f
        }
        return sixth * 60f
    }

    val hue = hueOf(red, green, blue)
    return AppColor.entries.filter { it != AppColor.GREY }.minBy {
        val other = hueOf((it.seed shr 16) and 0xFF, (it.seed shr 8) and 0xFF, it.seed and 0xFF)
        val apart = kotlin.math.abs(hue - other)
        minOf(apart, 360f - apart)
    }
}

private val codePattern = Regex("#?([0-9a-fA-F]{6})")

/** The colour that a code such as #1A5FD0 stands for, or null when it is no such code. */
fun colorFromCode(code: String): Int? =
    codePattern.matchEntire(code.trim())?.let { (0xFF000000L or it.groupValues[1].toLong(16)).toInt() }

fun codeOfColor(color: Int): String = "#%06X".format(color and 0xFFFFFF)

// Hues of the colour system used here, in degrees
private val nearRed = listOf(330f..360f, 0f..56f)
private val nearAmber = 66f..112f
private const val STRONGEST_CARD = 48f
private const val SOFT_CARD = 5f
/** Below this a colour is nearly grey. */
private const val FAINT = 14f

/**
 * Shades of [seed] for one design. How light each shade is stays the same for every colour, and that alone
 * decides whether words on it can be read. So yellow, black or white can be chosen as safely as blue.
 */
internal fun paletteOf(look: AppLook, seed: Int, isDark: Boolean): Palette {
    val (hue, strength) = FloatArray(3).also { ColorUtils.colorToM3HCT(seed, it) }
    fun shade(lightness: Float, most: Float = strength) = ColorUtils.M3HCTToColor(hue, minOf(strength, most), lightness).toLong()

    // A red or pink card would look like the card of an error
    val card = if (nearRed.any { hue in it }) SOFT_CARD else STRONGEST_CARD
    val isClassic = look == AppLook.CLASSIC
    val chosen = if (isClassic) minOf(card, 18f) else card
    val grey = if (isClassic) 5f else 2f
    // On an amber screen a warning is orange, on any other one it is amber
    val isAmber = hue in nearAmber && strength > FAINT
    val signs = if (isAmber) (if (isDark) AmberDark else AmberLight) else (if (isDark) TealDark else TealLight)
    return if (isDark) {
        signs.copy(
            background = 0xFF000000, card = shade(8f, grey), cardStrong = shade(14f, grey),
            text = shade(91f, grey), textMuted = shade(73f, grey), line = shade(29f, grey), edge = shade(60f, grey),
            primary = shade(80f), onPrimary = shade(18f), primaryContainer = shade(30f, card), onPrimaryContainer = shade(91f, card),
            chosen = shade(25f, chosen), onChosen = shade(91f, chosen)
        )
    } else {
        signs.copy(
            background = shade(98f, grey), card = shade(95f, grey), cardStrong = shade(91f, grey),
            text = shade(10f, grey), textMuted = shade(35f, grey), line = shade(81f, grey), edge = shade(50f, grey),
            primary = shade(40f), onPrimary = 0xFFFFFFFF, primaryContainer = shade(90f, card), onPrimaryContainer = shade(10f, card),
            chosen = shade(90f, chosen), onChosen = shade(10f, chosen)
        )
    }
}

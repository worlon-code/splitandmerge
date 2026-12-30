package com.splitandmerge.mkvslice.data.settings

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

/** The app's two designs. Pages and buttons are the same in each. Progress, lists and some names are drawn differently. */
enum class AppLook {
    CLASSIC, BLOCKS
}

/** The two drawings the app's icon can have. Each follows the app design and colour. */
enum class IconDesign {
    FILM, CARDS
}

data class SettingsState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultCapGb: Double = 9.0,
    val improveReliability: Boolean = true,
    val keepScreenOn: Boolean = false,
    val defaultOutputFolderUri: String = "",
    val lastOfferedVersionCode: Int = 0,
    /** How fast this phone re-encoded the last video. 0 when it hasn't made one yet. */
    val smoothPixelsPerSecond: Long = 0,
    val look: AppLook = AppLook.CLASSIC,
    /** The chosen colour, or null for the one that the design was drawn in. */
    val color: Int? = null,
    val isTourSeen: Boolean = false,
    /** The version that last asked for a star on GitHub. */
    val starAskedVersionCode: Int = 0,
    val iconDesign: IconDesign = IconDesign.FILM
)

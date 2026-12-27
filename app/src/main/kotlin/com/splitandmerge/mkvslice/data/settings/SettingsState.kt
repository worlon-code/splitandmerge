package com.splitandmerge.mkvslice.data.settings

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

/** The app's looks. The layout is the same in each. Apart from colours, only the progress of a job is drawn differently. */
enum class AppLook {
    TEAL, AMBER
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
    val look: AppLook = AppLook.TEAL
)

package com.splitandmerge.mkvslice.data.settings

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

data class SettingsState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultCapGb: Double = 9.0,
    val improveReliability: Boolean = true,
    val keepScreenOn: Boolean = false,
    val defaultOutputFolderUri: String = "",
    val lastOfferedVersionCode: Int = 0,
    /** How fast this phone re-encoded the last video. 0 when it hasn't made one yet. */
    val smoothPixelsPerSecond: Long = 0
)

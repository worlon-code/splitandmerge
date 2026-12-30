package com.splitandmerge.mkvslice.platform.icon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.data.settings.IconDesign
import com.splitandmerge.mkvslice.data.settings.SettingsState
import com.splitandmerge.mkvslice.theme.AppColor
import com.splitandmerge.mkvslice.theme.nearestAppColor
import com.splitandmerge.mkvslice.theme.ownColor

/** One of the icons the app can have on the home screen. Each is an activity-alias in the manifest. */
data class LauncherIcon(val design: IconDesign, val look: AppLook, val color: AppColor) {
    val aliasName: String
        get() = "com.splitandmerge.mkvslice.Icon" + listOf(design.name, look.name, color.name).joinToString("") { word ->
            word.lowercase().replaceFirstChar { it.uppercase() }
        }

    companion object {
        /** The one that is switched on in the manifest. */
        val DEFAULT = LauncherIcon(IconDesign.FILM, AppLook.CLASSIC, AppColor.TEAL)

        val all: List<LauncherIcon> = IconDesign.entries.flatMap { design ->
            AppLook.entries.flatMap { look -> AppColor.entries.map { LauncherIcon(design, look, it) } }
        }

        /** A colour that was typed or mixed gets the ready colour closest to it, because icons are made beforehand. */
        fun of(settings: SettingsState) = LauncherIcon(
            settings.iconDesign,
            settings.look,
            settings.color?.let(::nearestAppColor) ?: settings.look.ownColor
        )
    }
}

/** Puts [wanted] on the home screen in place of the icon that is there. Does nothing when it is there already. */
fun applyLauncherIcon(context: Context, wanted: LauncherIcon) {
    val packages = context.packageManager
    fun component(icon: LauncherIcon) = ComponentName(context.packageName, icon.aliasName)
    fun isOn(icon: LauncherIcon) = when (packages.getComponentEnabledSetting(component(icon))) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == LauncherIcon.DEFAULT
        else -> false
    }
    // The wanted one first, so that there is never a moment with no icon at all
    val changes = LauncherIcon.all.filter { isOn(it) != (it == wanted) }.sortedByDescending { it == wanted }
    if (changes.isEmpty()) return
    // The two states are written out at each call, where Android's lint can see that they are allowed ones
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packages.setComponentEnabledSettings(changes.map {
            PackageManager.ComponentEnabledSetting(
                component(it),
                if (it == wanted) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        })
    } else {
        changes.forEach {
            packages.setComponentEnabledSetting(
                component(it),
                if (it == wanted) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}

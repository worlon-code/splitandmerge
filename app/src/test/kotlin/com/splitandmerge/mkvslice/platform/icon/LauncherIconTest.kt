package com.splitandmerge.mkvslice.platform.icon

import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.data.settings.IconDesign
import com.splitandmerge.mkvslice.data.settings.SettingsState
import com.splitandmerge.mkvslice.theme.AppColor
import com.splitandmerge.mkvslice.theme.nearestAppColor
import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherIconTest {

    @Test
    fun `there is an icon for every drawing, design and colour`() {
        assertEquals(32, LauncherIcon.all.size)
        assertEquals(32, LauncherIcon.all.map { it.aliasName }.toSet().size)
    }

    @Test
    fun `a new installation has the icon that the manifest switches on`() {
        assertEquals(LauncherIcon.DEFAULT, LauncherIcon.of(SettingsState()))
        assertEquals("com.splitandmerge.mkvslice.IconFilmClassicTeal", LauncherIcon.DEFAULT.aliasName)
    }

    @Test
    fun `the icon follows the drawing, the design and the colour`() {
        val chosen = SettingsState(iconDesign = IconDesign.CARDS, look = AppLook.BLOCKS)
        assertEquals(LauncherIcon(IconDesign.CARDS, AppLook.BLOCKS, AppColor.AMBER), LauncherIcon.of(chosen))
        assertEquals(
            LauncherIcon(IconDesign.CARDS, AppLook.BLOCKS, AppColor.PINK),
            LauncherIcon.of(chosen.copy(color = AppColor.PINK.seed))
        )
    }

    @Test
    fun `a colour of one's own gets the closest ready one`() {
        AppColor.entries.forEach { assertEquals(it, nearestAppColor(it.seed)) }
        assertEquals(AppColor.ORANGE, nearestAppColor(0xFFFF0000.toInt()))
        assertEquals(AppColor.AMBER, nearestAppColor(0xFFFFEB3B.toInt()))
        assertEquals(AppColor.TEAL, nearestAppColor(0xFF00BCD4.toInt()))
        assertEquals(AppColor.BLUE, nearestAppColor(0xFF1565FF.toInt()))
        assertEquals(AppColor.PINK, nearestAppColor(0xFFE91E63.toInt()))
        assertEquals(AppColor.GREY, nearestAppColor(0xFF000000.toInt()))
        assertEquals(AppColor.GREY, nearestAppColor(0xFFFFFFFF.toInt()))
        assertEquals(AppColor.GREY, nearestAppColor(0xFF808890.toInt()))
    }
}

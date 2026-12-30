package com.splitandmerge.mkvslice.platform.icon

import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.splitandmerge.mkvslice.theme.AppColor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Switches through every icon on a real Android and reads back what a home screen would get. */
@RunWith(AndroidJUnit4::class)
class LauncherIconSwitchTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val packages = context.packageManager

    @After
    fun putTheDefaultBack() = applyLauncherIcon(context, LauncherIcon.DEFAULT)

    /** The entries a home screen finds for this app. */
    private fun entries() = packages.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName), 0
    )

    @Test
    fun everyIconCanBeTheOnlyOneOnTheHomeScreen() {
        // All of them on one picture, as Android draws them, to look at after the run
        val cell = 144
        val sheet = Bitmap.createBitmap(cell * AppColor.entries.size, cell * 4, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)

        LauncherIcon.all.forEachIndexed { index, icon ->
            applyLauncherIcon(context, icon)

            val found = entries()
            assertEquals("entries for $icon: ${found.map { it.activityInfo.name }}", 1, found.size)
            assertEquals(icon.aliasName, found.single().activityInfo.name)
            val started = packages.getLaunchIntentForPackage(context.packageName)!!.component
            assertEquals(ComponentName(context.packageName, icon.aliasName), started)

            val picture = found.single().activityInfo.loadIcon(packages)
            assertTrue("$icon is not an adaptive icon: $picture", picture is AdaptiveIconDrawable)
            picture.setBounds(0, 0, cell, cell)
            canvas.save()
            canvas.translate((index % AppColor.entries.size * cell).toFloat(), (index / AppColor.entries.size * cell).toFloat())
            picture.draw(canvas)
            canvas.restore()

            // Near the left edge of the middle there is only ground, so its colour shows which icon Android loaded
            val x = index % AppColor.entries.size * cell + cell / 8
            val y = index / AppColor.entries.size * cell + cell / 2
            assertEquals("ground of $icon", Integer.toHexString(icon.ground.toInt()), Integer.toHexString(sheet.getPixel(x, y)))
        }

        val folder = File(context.filesDir, "screenshots").apply { mkdirs() }
        File(folder, "launcher_icons.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

package com.splitandmerge.speedtest

import android.util.Log
import java.io.File

/** Every line goes to the log, to a file that adb can read, and to the screen. */
object Report {
    @Volatile var isRunning = false
    private val lines = StringBuilder()
    private var file: File? = null

    @Synchronized fun start(to: File) {
        lines.setLength(0)
        file = to.apply { parentFile?.mkdirs(); writeText("") }
    }

    @Synchronized fun line(message: String) {
        Log.i("SPEEDTEST", message)
        lines.append(message).append("\n\n")
        runCatching { file?.appendText(message + "\n") }
    }

    @Synchronized fun text(): String = lines.toString()
}

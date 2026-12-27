package com.splitandmerge.speedtest

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var text: TextView
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        text = TextView(this).apply { setPadding(32, 16, 32, 32); setTextIsSelectable(true) }
        val start = Button(this).apply { text = "Start the speed test"; setOnClickListener { begin(Intent()) } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(start)
            addView(ScrollView(context).apply { addView(this@MainActivity.text) })
        })
        if (state == null && intent.getBooleanExtra("go", false)) begin(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("go", false)) begin(intent)
    }

    private fun begin(from: Intent) {
        if (Report.isRunning) return
        startForegroundService(Intent(this, TestService::class.java).putExtras(from))
    }

    override fun onResume() {
        super.onResume()
        isInFront = true
        openAnotherApp = { isWindow ->
            handler.post {
                if (isWindow) runCatching { enterPictureInPictureMode(PictureInPictureParams.Builder().build()) }
                    .onFailure { Report.line("NOTE no small window: $it") }
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        comeBack = { handler.post { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        handler.post(refresh)
    }

    override fun onPause() {
        super.onPause()
        isInFront = false
        handler.removeCallbacks(refresh)
    }

    override fun onPictureInPictureModeChanged(isNow: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isNow, newConfig)
        isSmallWindow = isNow
    }

    private val refresh = object : Runnable {
        override fun run() {
            text.text = Report.text()
            handler.postDelayed(this, 1000)
        }
    }

    companion object {
        @Volatile var isInFront = false
        /** Only an app that is in front may open another one. */
        @Volatile var openAnotherApp: ((isWindow: Boolean) -> Unit)? = null
        @Volatile var comeBack: (() -> Unit)? = null
        @Volatile var isSmallWindow = false
    }
}

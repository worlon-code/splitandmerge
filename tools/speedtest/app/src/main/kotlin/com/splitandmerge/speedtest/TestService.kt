package com.splitandmerge.speedtest

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import java.io.File
import kotlin.concurrent.thread

class TestService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("test", "Speed test", NotificationManager.IMPORTANCE_LOW))
        val note = Notification.Builder(this, "test").setContentTitle("Speed test is running")
            .setSmallIcon(android.R.drawable.ic_media_play).setOngoing(true).build()
        startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (Report.isRunning) return START_NOT_STICKY
        Report.isRunning = true
        Report.start(File(getExternalFilesDir(null), "results.txt"))

        val seconds = intent?.getIntExtra("seconds", 0) ?: 0
        val only = intent?.getStringExtra("only")
        val countSeconds = intent?.getIntExtra("count", 0) ?: 0
        val longSeconds = intent?.getIntExtra("long", 0) ?: 0
        thread(name = "speed-test") {
            val power = getSystemService(PowerManager::class.java)
            val awake = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "speedtest:cpu").apply { acquire(3 * 3_600_000L) }
            // Keeps the screen on behind another app too, where Android still allows that
            @Suppress("DEPRECATION")
            val screen = power.newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK, "speedtest:screen").apply { acquire(3 * 3_600_000L) }
            try {
                SpeedTest(this, seconds, only).run { if (countSeconds > 0) countTwice(countSeconds); if (longSeconds > 0) longRun(longSeconds) else shortRuns() }
                Report.line("ALL DONE")
            } catch (e: Throwable) {
                Report.line("STOPPED: $e")
            } finally {
                screen.release()
                awake.release()
                Report.isRunning = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }
}

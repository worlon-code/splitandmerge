package com.splitandmerge.mkvslice.smooth

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.splitandmerge.mkvslice.domain.smooth.SmoothCodec
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/**
 * The first step of the smooth seeking plan: one button that measures the phone's encoder. It has an
 * icon of its own, in debug builds only.
 */
@AndroidEntryPoint
class SmoothTrialActivity : ComponentActivity() {

    @Inject lateinit var probe: FfprobeEngine
    @Inject lateinit var ffmpeg: com.splitandmerge.mkvslice.engine.FfmpegEngine
    @Inject lateinit var chip: com.splitandmerge.mkvslice.domain.smooth.ChipEncoder

    private val lines = mutableStateListOf<String>()
    private var busy by mutableStateOf(false)
    private lateinit var player: SurfaceView
    private val report by lazy { File(getExternalFilesDir(null), "smooth-trial.txt") }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        player = SurfaceView(this)
        setContent {
            MaterialTheme {
                Surface {
                    Column(Modifier.safeDrawingPadding().padding(16.dp), Arrangement.spacedBy(8.dp)) {
                        Text("Smooth seeking trial", style = MaterialTheme.typography.titleLarge)
                        val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                            uri?.let { start { tryOwnVideo(it) } }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { start { trySamples(small = false) } }, enabled = !busy) { Text("Run the trial") }
                            Button(onClick = { pick.launch(arrayOf("video/*", "application/*")) }, enabled = !busy) { Text("Try my video") }
                        }
                        if (Build.VERSION.SDK_INT >= 29) {
                            Button(onClick = { start { makeTestVideo() } }, enabled = !busy) { Text("Make a test video") }
                        }
                        AndroidView(factory = { player }, modifier = Modifier.width(160.dp).height(90.dp))
                        val scroll = rememberScrollState()
                        LaunchedEffect(lines.size) { scroll.animateScrollTo(scroll.maxValue) }
                        Column(Modifier.fillMaxWidth().verticalScroll(scroll)) {
                            lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
        // Lets a script start it with the video in files/rates.mp4, which is deleted afterwards
        if (savedInstanceState == null && intent.hasExtra("sizes")) {
            val video = File(filesDir, "rates.mp4")
            start { try { ChipSizeTrial(this, probe, ffmpeg, chip, ::say).run(video, intent.getBooleanExtra("whole", true)) } finally { video.delete() } }
        }
        // Lets a script start it: am start ... --ez small true
        if (savedInstanceState == null && intent.hasExtra("small")) {
            player.post { start { trySamples(small = intent.getBooleanExtra("small", true)) } }
        }
    }

    private fun trial() = SmoothTrial(this, probe, ::say)

    private suspend fun trySamples(small: Boolean) = with(trial()) {
        describePhone()
        if (small) {
            run(makeSample(640, 360, 30, 20, 2).path, WAYS, player.holder.surface)
        } else {
            run(makeSample(1920, 1080, 30, 60, 8, SmoothCodec.H264.encoder).path, WAYS, player.holder.surface)
            run(makeSample(3840, 2160, 24, 20, 30, SmoothCodec.H264.encoder).path, listOf(BEST, BEST.copy(phoneDecoder = true)), player.holder.surface)
        }
    }

    /** About 1 GB */
    @RequiresApi(29)
    private suspend fun makeTestVideo() {
        trial().makeTestVideo(seconds = 240, height = 1080, megabits = 35, encoder = SmoothCodec.H264.encoder)
    }

    private suspend fun tryOwnVideo(uri: Uri) {
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        trial().run { describePhone(); run(uri.toString(), WAYS, player.holder.surface) }
    }

    private fun start(work: suspend () -> Unit) {
        busy = true
        lifecycleScope.launch {
            try {
                work()
                say("FINISHED")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                say("STOPPED: ${e.message}")
            } finally {
                busy = false
            }
        }
    }

    private fun say(line: String) {
        Log.i("SMOOTH", line)
        report.appendText(line + "\n")
        runOnUiThread { lines += line }
    }

    private companion object {
        val BEST = SmoothTrial.Way(SmoothCodec.HEVC)
        val WAYS = listOf(
            SmoothTrial.Way(SmoothCodec.H264),
            SmoothTrial.Way(SmoothCodec.H264, profile = "high"),
            SmoothTrial.Way(SmoothCodec.H264, size = 1.5),
            BEST,
            BEST.copy(phoneDecoder = true),
            BEST.copy(size = 0.7)
        )
    }
}

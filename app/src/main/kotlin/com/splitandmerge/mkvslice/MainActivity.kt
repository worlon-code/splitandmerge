package com.splitandmerge.mkvslice

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.data.settings.ThemeMode
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.onboarding.FirstRunChecker
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidation
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidator
import com.splitandmerge.mkvslice.platform.icon.LauncherIcon
import com.splitandmerge.mkvslice.platform.icon.applyLauncherIcon
import com.splitandmerge.mkvslice.platform.icon.splashTheme
import com.splitandmerge.mkvslice.service.JobService
import com.splitandmerge.mkvslice.theme.VideoSplitterTheme
import com.splitandmerge.mkvslice.ui.components.FirstRunDialog
import com.splitandmerge.mkvslice.ui.components.FolderValidationDialog
import com.splitandmerge.mkvslice.ui.library.displayNameOf
import com.splitandmerge.mkvslice.ui.library.keepReadAccess
import com.splitandmerge.mkvslice.ui.nav.AppNav
import com.splitandmerge.mkvslice.ui.nav.OpenedVideo
import com.splitandmerge.mkvslice.ui.nav.Routes
import com.splitandmerge.mkvslice.ui.smooth.SmoothWindow
import com.splitandmerge.mkvslice.ui.smooth.smoothWindowState
import com.splitandmerge.mkvslice.ui.smooth.wantsSmallWindow
import com.splitandmerge.mkvslice.ui.star.StarDialog
import com.splitandmerge.mkvslice.ui.star.asksForStar
import com.splitandmerge.mkvslice.ui.tour.TourScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

private const val STAR_ASK_OPEN = "star_ask_open"

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            timber.log.Timber.d("POST_NOTIFICATIONS permission granted")
        } else {
            timber.log.Timber.d("POST_NOTIFICATIONS permission denied")
        }
    }

    @Inject lateinit var sharedPreferences: SharedPreferences
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var outputFolderValidator: OutputFolderValidator
    @Inject lateinit var firstRunChecker: FirstRunChecker
    @Inject lateinit var jobDao: JobDao

    // Pre-read result of the first-run DataStore check. Null means the read
    // hasn't completed yet; the splash screen is held open while it is null.
    // Using mutableStateOf so that the setContent closure recomposes as soon
    // as the value arrives, picking up the correct `initial` for collectAsState
    // before the splash dismisses and the first frame is shown to the user.
    private var preReadFirstRun by androidx.compose.runtime.mutableStateOf<Boolean?>(null)

    // Read before the first frame too, or the app would open in one look and jump to the other
    private var preReadSettings = com.splitandmerge.mkvslice.data.settings.SettingsState()

    // Set when another app asks to open a video here, until its page is shown
    private var openedVideo by mutableStateOf<OpenedVideo?>(null)

    // Decided when the app opens, so the question never comes up in the middle of something
    private var isStarAskOpen by mutableStateOf(false)

    private var isInSmallWindow by mutableStateOf(false)

    /** A smooth seeking job runs, so the app stays visible in a small window when another app is opened. */
    private var wantsSmallWindow = false

    /** This app opened the next screen itself, such as Android's file picker or a player. */
    private var isOpeningAScreen = false

    private val canHaveSmallWindow by lazy {
        packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    private fun smallWindow(): PictureInPictureParams = PictureInPictureParams.Builder()
        .setAspectRatio(Rational(16, 9))
        .apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(wantsSmallWindow && !isOpeningAScreen)
        }
        .build()

    /** From Android 12 on, Android opens the window itself when the user leaves the app. */
    private fun tellAndroidAboutSmallWindow() {
        if (!canHaveSmallWindow || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching { setPictureInPictureParams(smallWindow()) }
            .onFailure { timber.log.Timber.w(it, "No small window") }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!canHaveSmallWindow || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return
        if (!wantsSmallWindow || isOpeningAScreen) return
        // The user can forbid it in Android's settings
        runCatching { enterPictureInPictureMode(smallWindow()) }
            .onFailure { timber.log.Timber.w(it, "No small window") }
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        isOpeningAScreen = true
        tellAndroidAboutSmallWindow()
        super.startActivityForResult(intent, requestCode, options)
    }

    override fun onResume() {
        super.onResume()
        isOpeningAScreen = false
        tellAndroidAboutSmallWindow()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        timber.log.Timber.i("Small window: $isInPictureInPictureMode")
        isInSmallWindow = isInPictureInPictureMode
    }

    override fun onStart() {
        super.onStart()
        // Jobs still wait when Android ended the background work before their turn
        lifecycleScope.launch {
            (application as App).startupReadyDeferred.await()
            if (withContext(Dispatchers.IO) { jobDao.nextQueued() } == null) return@launch
            try {
                startForegroundService(Intent(this@MainActivity, JobService::class.java))
            } catch (e: IllegalStateException) {
                timber.log.Timber.w(e, "Could not go on with the waiting jobs")
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Changing the icon can close the app's screen, so it waits until the user has left it.
        // Not for a screen this app opened, not for a rotation, and not when the screen is switched off.
        if (isOpeningAScreen || isChangingConfigurations) return
        if (getSystemService(PowerManager::class.java)?.isInteractive == false) return
        val context = applicationContext
        (application as App).appScope.launch(Dispatchers.IO) {
            // Nor while a job runs or waits: the next time the user leaves is soon enough
            val jobs = jobDao.observeAll().first()
            if (jobs.any { it.status == JobStatus.RUNNING || it.status == JobStatus.QUEUED }) return@launch
            runCatching { applyLauncherIcon(context, LauncherIcon.of(settingsRepository.settingsFlow.first())) }
                .onFailure { timber.log.Timber.w(it, "Could not change the app icon") }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openVideoFrom(intent)
    }

    private fun openVideoFrom(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data?.takeIf { it.scheme == "content" } ?: return
        lifecycleScope.launch {
            // The other app answers these, so they must not hold up the screen
            val name = withContext(Dispatchers.IO) {
                keepReadAccess(this@MainActivity, uri)
                displayNameOf(this@MainActivity, uri)
            }
            openedVideo = OpenedVideo(uri.toString(), name)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()

        // Hold the splash until BOTH conditions are met:
        //   1. App-level startup recovery is complete (startupReadyDeferred).
        //   2. The first-run DataStore pre-read has resolved (preReadFirstRun != null).
        // This guarantees the first visible frame always has the correct state.
        val app = application as App
        splashScreen.setKeepOnScreenCondition {
            !app.startupReadyDeferred.isCompleted || preReadFirstRun == null
        }

        super.onCreate(savedInstanceState)

        // Pre-read DataStore on a lifecycle-aware coroutine. Keeps the splash
        // open via setKeepOnScreenCondition until this resolves. lifecycleScope
        // is cancelled automatically if the activity is destroyed before the
        // read completes (e.g. immediate back-press during splash).
        lifecycleScope.launch {
            preReadSettings = settingsRepository.settingsFlow.first()
            preReadFirstRun = firstRunChecker.isFirstRun()
        }

        isInSmallWindow = isInPictureInPictureMode
        lifecycleScope.launch {
            jobDao.observeAll().map { wantsSmallWindow(it) }.distinctUntilChanged().collect {
                wantsSmallWindow = it
                tellAndroidAboutSmallWindow()
            }
        }

        // Not after a rotation or from the recent apps list, where the same intent comes back
        val isFromRecents = (intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !isFromRecents) {
            openVideoFrom(intent)
        }

        isStarAskOpen = savedInstanceState?.getBoolean(STAR_ASK_OPEN) ?: false
        if (savedInstanceState == null && intent?.action != Intent.ACTION_VIEW) {
            lifecycleScope.launch {
                app.startupReadyDeferred.await()
                isStarAskOpen = asksForStar(
                    settings = settingsRepository.settingsFlow.first(),
                    versionCode = BuildConfig.VERSION_CODE,
                    isFirstRun = firstRunChecker.isFirstRun(),
                    jobs = jobDao.observeAll().first().map { it.status }
                )
            }
        }

        setContent {
            val settings by settingsRepository.settingsFlow.collectAsState(
                initial = preReadSettings
            )
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT  -> false
                ThemeMode.DARK   -> true
            }

            // Keep the screen on when the user has opted in AND a job is running.
            val anyJobRunning by remember {
                jobDao.observeAll().map { list ->
                    list.any { it.status == JobStatus.RUNNING }
                }
            }.collectAsState(initial = false)

            val view = LocalView.current
            DisposableEffect(settings.keepScreenOn, anyJobRunning) {
                val window = (view.context as android.app.Activity).window
                if (settings.keepScreenOn && anyJobRunning) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            // From Android 12 on, the opening screen can show the chosen icon too
            val icon = LauncherIcon.of(settings)
            LaunchedEffect(icon) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { this@MainActivity.splashScreen.setSplashScreenTheme(icon.splashTheme) }
                        .onFailure { timber.log.Timber.w(it, "Could not set the opening screen") }
                }
            }

            VideoSplitterTheme(darkTheme = darkTheme, look = settings.look, color = settings.color) {
                // Keeps the open page and what is typed in it while only the small window shows
                val pages = rememberSaveableStateHolder()
                if (isInSmallWindow) {
                    val windowState by remember { jobDao.observeAll().map { smoothWindowState(it) } }.collectAsState(initial = null)
                    windowState?.let { SmoothWindow(it) }
                } else {
                    pages.SaveableStateProvider("pages") { Pages(settings) }
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STAR_ASK_OPEN, isStarAskOpen)
    }

    private fun starWasAsked() {
        isStarAskOpen = false
        lifecycleScope.launch { settingsRepository.setStarAsked(BuildConfig.VERSION_CODE) }
    }

    /** The app's pages, the tour of a new installation, and the first question about a folder over them. */
    @Composable
    private fun Pages(settings: com.splitandmerge.mkvslice.data.settings.SettingsState) {
        // Track validation failures from the first-run folder picker.
        var firstRunValidationError by remember { mutableStateOf<OutputFolderValidation?>(null) }

        // preReadFirstRun is set by the lifecycleScope.launch above before the splash
        // dismisses (setKeepOnScreenCondition holds until non-null). So this `initial`
        // is always the real DataStore truth for the first visible frame. The ?: false
        // fallback is unreachable in normal operation but satisfies the non-null contract.
        val initialFirstRun = preReadFirstRun ?: false
        val firstRun by firstRunChecker.isFirstRunFlow.collectAsState(initial = initialFirstRun)
        // Only a new installation gets the tour, and only once
        val isTourOpen = firstRun && !settings.isTourSeen

        Surface(
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            if (isTourOpen) {
                TourScreen(
                    settings = settings,
                    onLook = { lifecycleScope.launch { settingsRepository.setLook(it) } },
                    onColor = { lifecycleScope.launch { settingsRepository.setColor(it) } },
                    onTheme = { lifecycleScope.launch { settingsRepository.setThemeMode(it) } },
                    onDone = {
                        // The tour asked for a star already
                        starWasAsked()
                        lifecycleScope.launch { settingsRepository.setTourSeen() }
                    }
                )
            } else {
                // Without a folder to save to, FirstRunDialog stands in front of it
                AppNav(
                    startDestination = Routes.LIBRARY,
                    openedVideo = openedVideo,
                    onOpenedVideoHandled = { openedVideo = null }
                )
            }
        }

        if (isStarAskOpen && !firstRun) StarDialog(onClose = ::starWasAsked)

        if (firstRun && !isTourOpen) {
            FirstRunDialog(onFolderPicked = { uri ->
                val validation = outputFolderValidator.validate(
                    uriString = uri.toString(),
                    requiredBytes = FirstRunChecker.ROOM_NEEDED,
                    assumePermissionPersisted = false
                )
                if (validation is OutputFolderValidation.Ok) {
                    try {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    } catch (_: Exception) {
                        // Permission take failed; folder validation already confirmed
                        // writability, so proceed anyway.
                    }
                    lifecycleScope.launch {
                        settingsRepository.setDefaultOutputFolderUri(uri.toString())
                        // DataStore emits → isFirstRunFlow emits false → dialog dismisses.
                    }
                } else {
                    // Show the reusable validation error dialog; FirstRunDialog stays
                    // open underneath until the user picks again.
                    firstRunValidationError = validation
                }
            })

            // Reuse the same FolderValidationDialog from the split/merge screens.
            FolderValidationDialog(
                validation = firstRunValidationError,
                onPickAgain = { firstRunValidationError = null },
                onDismiss = { firstRunValidationError = null }
            )
        }
    }
}

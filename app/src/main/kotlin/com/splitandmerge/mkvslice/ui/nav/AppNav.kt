package com.splitandmerge.mkvslice.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.splitandmerge.mkvslice.ui.cleanup.CleanupPatternsScreen
import com.splitandmerge.mkvslice.ui.cleanup.CleanupPatternsViewModel
import com.splitandmerge.mkvslice.ui.filedetails.FileDetailsScreen
import com.splitandmerge.mkvslice.ui.filedetails.FileDetailsViewModel
import com.splitandmerge.mkvslice.ui.library.LibraryScreen
import com.splitandmerge.mkvslice.ui.library.LibraryScreenTablet
import com.splitandmerge.mkvslice.ui.library.LibraryViewModel
import com.splitandmerge.mkvslice.ui.library.JobsScreen
import com.splitandmerge.mkvslice.ui.library.MainTab
import com.splitandmerge.mkvslice.ui.mergeconfig.MergeConfigScreen
import com.splitandmerge.mkvslice.ui.mergeorder.MergeOrderScreen
import com.splitandmerge.mkvslice.ui.mergeorder.MergeOrderViewModel
import com.splitandmerge.mkvslice.ui.onboarding.OnboardingScreen
import com.splitandmerge.mkvslice.ui.progress.JobProgressScreen
import com.splitandmerge.mkvslice.ui.progress.JobProgressViewModel
import com.splitandmerge.mkvslice.ui.result.MergeResultScreen
import com.splitandmerge.mkvslice.ui.result.MergeResultViewModel
import com.splitandmerge.mkvslice.ui.result.SplitResultScreen
import com.splitandmerge.mkvslice.ui.settings.SettingsLinks
import com.splitandmerge.mkvslice.ui.settings.SettingsScreen
import com.splitandmerge.mkvslice.ui.settings.SettingsViewModel
import com.splitandmerge.mkvslice.ui.settings.UpdatesScreen
import com.splitandmerge.mkvslice.ui.splitconfig.SplitConfigScreen
import com.splitandmerge.mkvslice.ui.smooth.SmoothScreen
import com.splitandmerge.mkvslice.ui.splitmany.SplitManyScreen
import com.splitandmerge.mkvslice.ui.oss.OssNoticesScreen
import com.splitandmerge.mkvslice.ui.logs.LogViewerScreen
import com.splitandmerge.mkvslice.ui.logs.LogViewerViewModel
import com.splitandmerge.mkvslice.ui.rename.RenameVideosScreen
import com.splitandmerge.mkvslice.ui.rename.RenameVideosViewModel
import com.splitandmerge.mkvslice.ui.help.HelpScreen
import com.splitandmerge.mkvslice.domain.model.JobType

/** A video that another app asked this one to open. */
data class OpenedVideo(val uri: String, val name: String)

@Composable
fun AppNav(
    startDestination: String = Routes.ONBOARDING,
    onOnboardingFinished: () -> Unit = {},
    openedVideo: OpenedVideo? = null,
    onOpenedVideoHandled: () -> Unit = {}
) {
    val navController = rememberNavController()

    // A video opened from another app starts the split flow, with the library behind it
    LaunchedEffect(openedVideo) {
        if (openedVideo != null) {
            navController.navigate(Routes.splitConfig(openedVideo.uri, openedVideo.name)) {
                popUpTo(Routes.LIBRARY) { inclusive = false }
            }
            onOpenedVideoHandled()
        }
    }
    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 600

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Routes.ONBOARDING) { entry ->
            val nav = ScreenNav(navController, entry)
            OnboardingScreen(
                onFinished = {
                    onOnboardingFinished()
                    nav.navigate(Routes.LIBRARY) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.LIBRARY) { entry ->
            val nav = ScreenNav(navController, entry)
            val libraryViewModel: LibraryViewModel = hiltViewModel()
            if (isTablet) {
                LibraryScreenTablet(
                    viewModel = libraryViewModel,
                    onNavigateToSettings = { nav.navigate(Routes.SETTINGS) },
                    onStartSplitFlow = { uri, filename -> nav.navigate(Routes.splitConfig(uri, filename)) },
                    onStartMergeFlow = { nav.navigate(Routes.mergeOrder()) },
                    onStartDefaultTracksFlow = { nav.navigate(Routes.DEFAULT_TRACKS_FLOW) },
                    onNavigateToJobDetail = { jobId ->
                        nav.navigate(Routes.jobProgress(jobId))
                    },
                    onNavigateToSplitResult = { jobId ->
                        nav.navigate(Routes.splitResult(jobId))
                    },
                    onNavigateToMergeResult = { jobId ->
                        nav.navigate(Routes.mergeResult(jobId))
                    },
                    onStartSplitManyFlow = { uris -> nav.navigate(Routes.splitMany(uris)) },
                    onStartSmoothFlow = { nav.navigate(Routes.SMOOTH) },
                    onStartRenameFlow = { nav.navigate(Routes.RENAME_VIDEOS) },
                    onOpenJobs = { nav.navigate(Routes.JOBS) }
                )
            } else {
                LibraryScreen(
                    viewModel = libraryViewModel,
                    onNavigateToSettings = { nav.navigate(Routes.SETTINGS) },
                    onStartSplitFlow = { uri, filename -> nav.navigate(Routes.splitConfig(uri, filename)) },
                    onStartMergeFlow = { nav.navigate(Routes.mergeOrder()) },
                    onStartDefaultTracksFlow = { nav.navigate(Routes.DEFAULT_TRACKS_FLOW) },
                    onNavigateToJobDetail = { jobId ->
                        nav.navigate(Routes.jobProgress(jobId))
                    },
                    onNavigateToSplitResult = { jobId ->
                        nav.navigate(Routes.splitResult(jobId))
                    },
                    onNavigateToMergeResult = { jobId ->
                        nav.navigate(Routes.mergeResult(jobId))
                    },
                    onStartSplitManyFlow = { uris -> nav.navigate(Routes.splitMany(uris)) },
                    onStartSmoothFlow = { nav.navigate(Routes.SMOOTH) },
                    onStartRenameFlow = { nav.navigate(Routes.RENAME_VIDEOS) },
                    onOpenJobs = { nav.navigate(Routes.JOBS) }
                )
            }
        }

        composable(Routes.JOBS) { entry ->
            val nav = ScreenNav(navController, entry)
            JobsScreen(
                viewModel = hiltViewModel(),
                isTablet = isTablet,
                onSelectTab = { tab ->
                    when (tab) {
                        MainTab.HOME -> nav.popBackStack(Routes.LIBRARY, inclusive = false)
                        MainTab.JOBS -> {}
                        MainTab.SETTINGS -> nav.navigate(Routes.SETTINGS) { popUpTo(Routes.LIBRARY) }
                    }
                },
                onNavigateToJobDetail = { nav.navigate(Routes.jobProgress(it)) },
                onNavigateToSplitResult = { nav.navigate(Routes.splitResult(it)) },
                onNavigateToMergeResult = { nav.navigate(Routes.mergeResult(it)) }
            )
        }

        composable(
            route = Routes.FILE_DETAILS,
            arguments = listOf(
                navArgument("uri") { type = NavType.StringType },
                navArgument("filename") { type = NavType.StringType }
            )
        ) { entry ->
            val nav = ScreenNav(navController, entry)
            val uri = entry.arguments?.getString("uri") ?: ""
            val filename = entry.arguments?.getString("filename") ?: ""
            val fileDetailsViewModel: FileDetailsViewModel = hiltViewModel()
            
            androidx.compose.runtime.LaunchedEffect(uri) {
                if (uri.isNotEmpty()) {
                    fileDetailsViewModel.probeFile(uri, filename)
                }
            }

            FileDetailsScreen(
                viewModel = fileDetailsViewModel,
                onBack = { nav.popBackStack() },
                // Split is the page that opened this one
                onSplit = { nav.popBackStack() }
            )
        }

        composable(
            route = Routes.SPLIT_CONFIG,
            arguments = listOf(
                navArgument("uri") { type = NavType.StringType },
                navArgument("filename") { type = NavType.StringType }
            )
        ) { entry ->
            val nav = ScreenNav(navController, entry)
            val uri = entry.arguments?.getString("uri") ?: ""
            val filename = entry.arguments?.getString("filename") ?: ""
            SplitConfigScreen(
                viewModel = hiltViewModel(),
                isTablet = isTablet,
                onBack = { nav.popBackStack() },
                onOpenDetails = { nav.navigate(Routes.fileDetails(uri, filename)) },
                onPickedAnother = { newUri, newName ->
                    nav.navigate(Routes.splitConfig(newUri, newName)) { popUpTo(Routes.LIBRARY) { inclusive = false } }
                },
                onPickedSeveral = { uris ->
                    nav.navigate(Routes.splitMany(uris)) { popUpTo(Routes.LIBRARY) { inclusive = false } }
                },
                onStarted = { jobId ->
                    nav.navigate(Routes.jobProgress(jobId)) { popUpTo(Routes.LIBRARY) { inclusive = false } }
                }
            )
        }

        composable(
            route = Routes.SPLIT_MANY,
            arguments = listOf(navArgument("uris") { type = NavType.StringType })
        ) { entry ->
            val nav = ScreenNav(navController, entry)
            SplitManyScreen(
                viewModel = hiltViewModel(),
                isTablet = isTablet,
                onBack = { nav.popBackStack() },
                // The library shows the queue
                onStarted = { nav.popBackStack(Routes.LIBRARY, inclusive = false) }
            )
        }

        composable(Routes.SMOOTH) { entry ->
            val nav = ScreenNav(navController, entry)
            SmoothScreen(
                viewModel = hiltViewModel(),
                onBack = { nav.popBackStack() },
                // The library shows the queue
                onStarted = { nav.popBackStack(Routes.LIBRARY, inclusive = false) },
                isTablet = isTablet
            )
        }

        composable(
            route = Routes.JOB_PROGRESS,
            arguments = listOf(navArgument("jobId") { type = NavType.StringType })
        ) { entry ->
            val nav = ScreenNav(navController, entry)
            val jobId = entry.arguments?.getString("jobId") ?: "1"
            val progressViewModel: JobProgressViewModel = hiltViewModel()
            JobProgressScreen(
                viewModel = progressViewModel,
                jobId = jobId,
                onNavigateToResult = { id ->
                    when (progressViewModel.state.value.jobType) {
                        JobType.MERGE, JobType.SMOOTH -> nav.navigate(Routes.mergeResult(id)) {
                            popUpTo(Routes.LIBRARY) { inclusive = false }
                        }
                        // It changes files in place, so there is no result page to show
                        JobType.SET_DEFAULT_TRACKS -> nav.popBackStack(Routes.LIBRARY, false)
                        else -> nav.navigate(Routes.splitResult(id)) {
                            popUpTo(Routes.LIBRARY) { inclusive = false }
                        }
                    }
                },
                // Back to the list that the job was opened from
                onCancelOrBack = {
                    val isFromJobs = navController.previousBackStackEntry?.destination?.route == Routes.JOBS
                    nav.popBackStack(if (isFromJobs) Routes.JOBS else Routes.LIBRARY, inclusive = false)
                },
                isTablet = isTablet
            )
        }

        composable(
            route = Routes.SPLIT_RESULT,
            arguments = listOf(navArgument("jobId") { type = NavType.StringType })
        ) { entry ->
            val nav = ScreenNav(navController, entry)
            val jobId = entry.arguments?.getString("jobId") ?: "1"
            SplitResultScreen(
                jobId = jobId,
                onMergePartsShortcut = { nav.navigate(Routes.mergeOrder(fromJob = jobId)) },
                onNavigateHome = { nav.popBackStack(Routes.LIBRARY, false) },
                isTablet = isTablet
            )
        }

        composable(
            route = Routes.MERGE_ORDER,
            arguments = listOf(
                navArgument("fromJob") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { entry ->
            val nav = ScreenNav(navController, entry)
            val mergeOrderViewModel: com.splitandmerge.mkvslice.ui.mergeorder.MergeOrderViewModel = hiltViewModel()
            com.splitandmerge.mkvslice.ui.mergeorder.MergeOrderScreen(
                viewModel = mergeOrderViewModel,
                onBack = { nav.popBackStack() },
                onContinue = { nav.navigate(Routes.mergeConfig(mergeOrderViewModel.getPartsUris())) },
                isTablet = isTablet
            )
        }

        composable(
            route = Routes.MERGE_CONFIG,
            arguments = listOf(navArgument("uris") { type = NavType.StringType })
        ) { entry ->
            val nav = ScreenNav(navController, entry)
            val uris = entry.arguments?.getString("uris") ?: ""
            val mergeConfigViewModel: com.splitandmerge.mkvslice.ui.mergeconfig.MergeConfigViewModel = hiltViewModel()
            
            androidx.compose.runtime.LaunchedEffect(uris) {
                mergeConfigViewModel.initMock(uris)
            }
            // The page before has looked at the parts already. Without it, the page shows only their number.
            val parts = androidx.compose.runtime.remember(uris) {
                navController.previousBackStackEntry?.takeIf { it.destination.route == Routes.MERGE_ORDER }?.let { before ->
                    runCatching {
                        androidx.lifecycle.ViewModelProvider(before)[com.splitandmerge.mkvslice.ui.mergeorder.MergeOrderViewModel::class.java].state.value.parts
                    }.getOrNull()
                }.orEmpty()
            }
            
            com.splitandmerge.mkvslice.ui.mergeconfig.MergeConfigScreen(
                viewModel = mergeConfigViewModel,
                onBack = { nav.popBackStack() },
                onConfirm = { jobId ->
                    nav.navigate(Routes.jobProgress(jobId)) {
                        popUpTo(Routes.LIBRARY) { inclusive = false }
                    }
                },
                isTablet = isTablet,
                parts = parts
            )
        }

        composable(
            route = Routes.MERGE_RESULT,
            arguments = listOf(navArgument("jobId") { type = NavType.StringType })
        ) { entry ->
            val nav = ScreenNav(navController, entry)
            val jobId = entry.arguments?.getString("jobId") ?: "1"
            val mergeResultViewModel: MergeResultViewModel = hiltViewModel()
            MergeResultScreen(
                viewModel = mergeResultViewModel,
                onNavigateHome = { nav.popBackStack(Routes.LIBRARY, false) },
                isTablet = isTablet
            )
        }

        composable(Routes.SETTINGS) { entry ->
            val nav = ScreenNav(navController, entry)
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            SettingsScreen(
                viewModel = settingsViewModel,
                links = SettingsLinks(
                    onCleanupRules = { nav.navigate(Routes.CLEANUP_PATTERNS) },
                    onRenameVideos = { nav.navigate(Routes.RENAME_VIDEOS) },
                    onHelp = { nav.navigate(Routes.HELP) },
                    onLogs = { nav.navigate(Routes.LOGS) },
                    onLicences = { nav.navigate(Routes.OSS_NOTICES) },
                    onUpdates = { nav.navigate(Routes.UPDATES) }
                ),
                onSelectTab = { tab ->
                    when (tab) {
                        MainTab.HOME -> nav.popBackStack(Routes.LIBRARY, inclusive = false)
                        MainTab.JOBS -> nav.navigate(Routes.JOBS) { popUpTo(Routes.LIBRARY) }
                        MainTab.SETTINGS -> {}
                    }
                }
            )
        }

        composable(Routes.UPDATES) { entry ->
            val nav = ScreenNav(navController, entry)
            UpdatesScreen(viewModel = hiltViewModel(), onBack = { nav.popBackStack() })
        }

        composable(Routes.HELP) { entry ->
            val nav = ScreenNav(navController, entry)
            HelpScreen(
                onBack = { nav.popBackStack() }
            )
        }

        composable(Routes.RENAME_VIDEOS) { entry ->
            val nav = ScreenNav(navController, entry)
            val renameViewModel: RenameVideosViewModel = hiltViewModel()
            RenameVideosScreen(
                viewModel = renameViewModel,
                onBack = { nav.popBackStack() }
            )
        }

        composable(Routes.LOGS) { entry ->
            val nav = ScreenNav(navController, entry)
            val logsViewModel: LogViewerViewModel = hiltViewModel()
            LogViewerScreen(
                viewModel = logsViewModel,
                onBack = { nav.popBackStack() }
            )
        }

        composable(Routes.CLEANUP_PATTERNS) { entry ->
            val nav = ScreenNav(navController, entry)
            val cleanupViewModel: CleanupPatternsViewModel = hiltViewModel()
            CleanupPatternsScreen(viewModel = cleanupViewModel, onBack = { nav.popBackStack() })
        }

        composable(Routes.OSS_NOTICES) { entry ->
            val nav = ScreenNav(navController, entry)
            OssNoticesScreen(
                onBack = { nav.popBackStack() }
            )
        }

        composable(Routes.DEFAULT_TRACKS_FLOW) { entry ->
            val nav = ScreenNav(navController, entry)
            val defaultTracksViewModel: com.splitandmerge.mkvslice.ui.defaulttracks.DefaultTracksViewModel = hiltViewModel()
            com.splitandmerge.mkvslice.ui.defaulttracks.DefaultTracksFlowScreen(
                viewModel = defaultTracksViewModel,
                onBack = { nav.popBackStack() }
            )
        }
    }
}

/**
 * Moves on from one screen, for as long as that screen is the one in front. While a screen closes it can
 * still be pressed: a second press on its back arrow would close the screen behind it too, down to an
 * empty window, and a second press on a button would open the next screen twice.
 */
internal class ScreenNav(private val controller: NavController, private val entry: NavBackStackEntry) {
    private val isInFront get() = controller.currentBackStackEntry?.id == entry.id

    fun navigate(route: String, builder: NavOptionsBuilder.() -> Unit = {}) {
        if (isInFront) controller.navigate(route, builder)
    }

    fun popBackStack() {
        if (isInFront) controller.popBackStack()
    }

    fun popBackStack(route: String, inclusive: Boolean) {
        if (isInFront) controller.popBackStack(route, inclusive)
    }
}

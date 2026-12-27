package com.splitandmerge.mkvslice.ui.nav

object Routes {
    const val ONBOARDING = "onboarding"
    const val LIBRARY = "library"
    const val JOBS = "jobs"
    const val DEFAULT_TRACKS_FLOW = "default_tracks_flow"
    const val FILE_DETAILS = "file_details?uri={uri}&filename={filename}"
    const val SPLIT_CONFIG = "split_config?uri={uri}&filename={filename}&sizeBytes={sizeBytes}&durationSec={durationSec}"
    const val SPLIT_MANY = "split_many?uris={uris}"
    const val SMOOTH = "smooth_seeking"
    const val SPLIT_CONFIRM = "split_confirm"
    const val JOB_PROGRESS = "job_progress/{jobId}"
    const val SPLIT_RESULT = "split_result/{jobId}"
    const val MERGE_ORDER = "merge_order?fromJob={fromJob}"
    const val MERGE_CONFIG = "merge_config?uris={uris}"
    const val MERGE_RESULT = "merge_result/{jobId}"
    const val SETTINGS = "settings"
    const val CLEANUP_PATTERNS = "cleanup_patterns"
    const val OSS_NOTICES = "oss_notices"
    const val LOGS = "logs"
    const val RENAME_VIDEOS = "rename_videos"
    const val HELP = "help"

    fun jobProgress(jobId: String) = "job_progress/$jobId"
    fun splitResult(jobId: String) = "split_result/$jobId"
    fun mergeResult(jobId: String) = "merge_result/$jobId"
    
    /** Opens the merge list, with the parts of a finished split in it when [fromJob] is given. */
    fun mergeOrder(fromJob: String? = null) = if (fromJob == null) "merge_order" else "merge_order?fromJob=$fromJob"

    fun mergeConfig(uris: String): String {
        return "merge_config?uris=${android.net.Uri.encode(uris)}"
    }
    
    fun fileDetails(uri: String, filename: String): String {
        return "file_details?uri=${android.net.Uri.encode(uri)}&filename=${android.net.Uri.encode(filename)}"
    }
    
    /** Split settings for several videos at once. */
    fun splitMany(uris: List<String>) = "split_many?uris=${android.net.Uri.encode(uris.distinct().joinToString("\n"))}"

    fun urisFrom(argument: String?): List<String> = argument.orEmpty().split("\n").filter { it.isNotBlank() }

    fun splitConfig(uri: String, filename: String, sizeBytes: Long, durationSec: Double): String {
        return "split_config?uri=${android.net.Uri.encode(uri)}&filename=${android.net.Uri.encode(filename)}&sizeBytes=$sizeBytes&durationSec=$durationSec"
    }
}

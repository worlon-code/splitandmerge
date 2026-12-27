package com.splitandmerge.mkvslice.ui.help

import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.ui.graphics.vector.ImageVector
import com.splitandmerge.mkvslice.R

/** One guide. [shortTitle] is for the small buttons of the second look. */
internal class HelpTopic(
    val title: String,
    val shortTitle: String,
    val icon: ImageVector,
    @DrawableRes val picture: Int?,
    val steps: List<String>
)

internal val helpTopics = listOf(
    HelpTopic(
        "Split a video", "Split", Icons.Default.CallSplit, R.drawable.s5_split_config_phone,
        listOf(
            "On Home, tap Split and pick a video. Pick several to give them the same settings. They are split one after the other.",
            "Choose the largest size of a part, or how many parts you want. The screen shows where the cuts will be.",
            "All audio and subtitles go into the parts. Tap the tracks to leave some out.",
            "Check where the parts are saved, then tap Start.",
            "You can leave the app while it works. The progress is in Jobs and in the notification.",
            "If a split stops halfway, open it in Jobs and tap Resume. The finished parts are kept."
        )
    ),
    HelpTopic(
        "Merge parts", "Merge", Icons.Default.CallMerge, R.drawable.s10_merge_order,
        listOf(
            "On Home, tap Merge and pick the parts of one video.",
            "Check the order. Drag a part to move it, or use its menu to move it up or down.",
            "Tap Next, choose a name and start. Nothing is encoded again, so it is fast and the picture stays the same."
        )
    ),
    HelpTopic(
        "Smooth seeking", "Smooth", Icons.Default.FastForward, null,
        listOf(
            "Use this for videos that take long to go on after you jump in them. On Home, tap Smooth seeking.",
            "Pick one or several videos, or a whole folder. Each one is looked at first, and the ones that need it are ticked.",
            "Choose how large the new picture may be and start. This is the only feature that encodes the video again, so it takes time. Keep the phone charging.",
            "You get a new MKV file with \"(smooth)\" in its name. Sound and subtitles are copied, and your original video stays as it is.",
            "HDR, Dolby Vision, 10 bit, 3D and interlaced videos are left out, because the phone's encoder would spoil them."
        )
    ),
    HelpTopic(
        "Default tracks", "Tracks", Icons.Default.Flag, R.drawable.s12_set_default_tracks_list,
        listOf(
            "On Home, tap Default tracks. Pick MKV files, or a folder with all the folders inside it.",
            "Tap a file and choose which audio and which subtitles start by themselves.",
            "To give every similar file in the list the same choice, tap Use for similar files. Then apply the changes."
        )
    ),
    HelpTopic(
        "Rename videos", "Rename", Icons.Default.Edit, R.drawable.s14_rename_preview,
        listOf(
            "On Home, tap Rename. Pick videos, or a folder with or without the folders inside it.",
            "Look at the new names. Tap one to type your own, or to see how the rules made it.",
            "Untick what should stay as it is, then tap Rename. Names that are already taken are marked."
        )
    ),
    HelpTopic(
        "Cleanup rules", "Rules", Icons.Default.CleaningServices, R.drawable.s15a_cleanup_patterns_phone,
        listOf(
            "In Settings, open Cleanup rules. They take site names, resolution and other words out of file names.",
            "Type a file name under \"Try it\" to see at once what comes out, step by step.",
            "Switch rules off, change them or add your own. You can save them to a file and load them on another phone."
        )
    ),
    HelpTopic(
        "Home and jobs", "Home", Icons.Default.Home, R.drawable.s2_library_phone,
        listOf(
            "Home starts everything: Split, Merge, Smooth seeking, Default tracks and Rename.",
            "What is running now is on Home too, with its progress. Tap it for more.",
            "Jobs lists everything you did. Tap a finished job to open, share or check its files."
        )
    )
)

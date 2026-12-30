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
import androidx.compose.material.icons.filled.Palette
import androidx.compose.ui.graphics.vector.ImageVector
import com.splitandmerge.mkvslice.R
import com.splitandmerge.mkvslice.data.settings.AppLook

/** One guide. [shortTitle] is for the small buttons of the Blocks design, and each design has its own picture. */
internal class HelpTopic(
    val title: String,
    val shortTitle: String,
    val icon: ImageVector,
    @DrawableRes private val classic: Int,
    @DrawableRes private val blocks: Int,
    val steps: List<String>
) {
    @DrawableRes
    fun picture(look: AppLook): Int = if (look == AppLook.BLOCKS) blocks else classic
}

internal val helpTopics = listOf(
    HelpTopic(
        "Split a video", "Split", Icons.Default.CallSplit, R.drawable.help_split, R.drawable.help_split_blocks,
        listOf(
            "On Home, tap Split and pick a video. Pick several to give them the same settings. They are split one after the other.",
            "Choose the largest size of a part, or how many parts you want. The screen shows where the cuts will be.",
            "All audio and subtitles go into the parts. Tap the tracks to leave some out.",
            "Check where the parts are saved, then tap Start.",
            "You can leave the app while it works. Jobs and the notification show how many percent are done.",
            "If a split stops halfway, open it in Jobs and tap Resume. The finished parts are kept."
        )
    ),
    HelpTopic(
        "Merge parts", "Merge", Icons.Default.CallMerge, R.drawable.help_merge, R.drawable.help_merge_blocks,
        listOf(
            "On Home, tap Merge and pick the parts of one video.",
            "Check the order. Drag a part to move it, or use its menu to move it up or down.",
            "Tap Next, choose a name and start. Nothing is encoded again, so it is fast and the picture stays the same."
        )
    ),
    HelpTopic(
        "Smooth seeking", "Smooth", Icons.Default.FastForward, R.drawable.help_smooth, R.drawable.help_smooth_blocks,
        listOf(
            "Use this for videos that take long to go on after you jump in them. On Home, tap Smooth seeking.",
            "Pick one or several videos, or a whole folder. Each one is looked at first, and the ones that need it are ticked.",
            "Choose how large the new picture may be and start. This is the only feature that encodes the video again, so it takes time. Keep the phone charging.",
            "When you open another app meanwhile, a small window with the progress stays on the screen. Leave it open: without it, the phone slows the work down after some minutes. To open the app again, tap the window, then the button with the arrows.",
            "You get a new MKV file with \"(smooth)\" in its name. Sound and subtitles are copied, and your original video stays as it is.",
            "HDR, Dolby Vision, 10 bit, 3D and interlaced videos are left out, because the phone's encoder would spoil them."
        )
    ),
    HelpTopic(
        "Default tracks", "Tracks", Icons.Default.Flag, R.drawable.help_tracks, R.drawable.help_tracks_blocks,
        listOf(
            "On Home, tap Default tracks. Pick MKV files, or a folder with all the folders inside it.",
            "Tap a file and choose which audio and which subtitles start by themselves.",
            "To give every similar file in the list the same choice, tap Use for similar files. Then apply the changes."
        )
    ),
    HelpTopic(
        "Rename videos", "Rename", Icons.Default.Edit, R.drawable.help_rename, R.drawable.help_rename_blocks,
        listOf(
            "On Home, tap Rename. Pick videos, or a folder with or without the folders inside it.",
            "Look at the new names. Tap one to type your own, or to see how the rules made it.",
            "Untick what should stay as it is, then tap Rename. Names that are already taken are marked."
        )
    ),
    HelpTopic(
        "Cleanup rules", "Rules", Icons.Default.CleaningServices, R.drawable.help_rules, R.drawable.help_rules_blocks,
        listOf(
            "In Settings, open the cleanup rules. They take site names, resolution and other words out of file names.",
            "Type a file name under \"Try it\" to see at once what comes out, step by step.",
            "Switch rules off, change them or add your own. You can save them to a file and load them on another phone."
        )
    ),
    HelpTopic(
        "Home and jobs", "Home", Icons.Default.Home, R.drawable.help_home, R.drawable.help_home_blocks,
        listOf(
            "Home starts everything: Split, Merge, Smooth seeking, Default tracks and Rename.",
            "What is running now is on Home too, with its progress. Tap it for more.",
            "Jobs lists everything you did. Tap a finished job to open, share or check its files.",
            "To cancel or delete several jobs at once, press and hold one in Jobs, then tap the others. Deleting only takes them off the list. Your videos stay."
        )
    ),
    HelpTopic(
        "Design and colour", "Colours", Icons.Default.Palette, R.drawable.help_colours, R.drawable.help_colours_blocks,
        listOf(
            "In Settings, choose a design. Classic shows progress as a ring, Blocks shows it as numbered blocks that fill up.",
            "Tap a colour, or the last dot to mix your own. Every colour works in both designs.",
            "Under App icon, pick one of the two icons. The one you pick follows your design and colour, and changes after you leave the app.",
            "Choose light, dark, or the same as your phone. Errors and warnings keep their own colours, so they always stand out."
        )
    )
)

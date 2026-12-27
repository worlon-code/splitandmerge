package com.splitandmerge.mkvslice.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** A short remark above a list, for something the user should know but that stops nothing. */
@Composable
fun NoticeBar(text: String, modifier: Modifier = Modifier) = Note(text, modifier, tone = Tone.WARNING)

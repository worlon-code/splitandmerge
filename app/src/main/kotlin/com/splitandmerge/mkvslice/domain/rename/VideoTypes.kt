package com.splitandmerge.mkvslice.domain.rename

val VIDEO_EXTENSIONS = setOf("mkv", "mp4", "m4v", "mov", "avi", "webm")

/** Everything that FFmpeg can read a video from, for what doesn't have to write the same format again. */
val READABLE_VIDEO_EXTENSIONS = VIDEO_EXTENSIONS + setOf(
    "ts", "m2ts", "mts", "wmv", "asf", "flv", "f4v", "mpg", "mpeg", "m2v", "vob", "3gp", "3g2", "ogv", "divx", "rm", "rmvb"
)

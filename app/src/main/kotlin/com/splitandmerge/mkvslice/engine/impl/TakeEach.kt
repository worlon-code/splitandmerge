package com.splitandmerge.mkvslice.engine.impl

import java.util.concurrent.ConcurrentHashMap

/**
 * Takes every entry out of the map and hands it to [action], also while other threads take some out.
 *
 * Don't copy the keys with `toList()` for this. It asks for the size first, and when the only entry
 * goes away right after that, it fails with a NoSuchElementException.
 */
internal inline fun <K : Any, V : Any> ConcurrentHashMap<K, V>.takeEach(action: (K, V) -> Unit) {
    for (key in keys) {
        remove(key)?.let { action(key, it) }
    }
}

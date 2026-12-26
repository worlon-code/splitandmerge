package com.splitandmerge.mkvslice.engine.impl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

class TakeEachTest {

    @Test
    fun `every entry is handed over once and the map is empty`() {
        val map = ConcurrentHashMap(mapOf("a" to 1L, "b" to 2L, "c" to 3L))
        val taken = mutableMapOf<String, Long>()
        map.takeEach { key, value -> taken[key] = value }
        assertEquals(mapOf("a" to 1L, "b" to 2L, "c" to 3L), taken)
        assertTrue(map.isEmpty())
    }

    @Test
    fun `an entry that another thread takes out at the same time does no harm`() {
        val map = ConcurrentHashMap<String, Long>()
        val end = System.nanoTime() + 300_000_000L
        val other = thread {
            while (System.nanoTime() < end) {
                map["run"] = 1L
                map.remove("run")
            }
        }
        try {
            while (System.nanoTime() < end) map.takeEach { _, _ -> }
        } finally {
            other.join()
        }
        assertTrue(map.isEmpty())
    }
}

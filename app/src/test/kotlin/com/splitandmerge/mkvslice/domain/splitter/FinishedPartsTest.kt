package com.splitandmerge.mkvslice.domain.splitter

import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.domain.model.PartStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class FinishedPartsTest {

    private val cuts = listOf(10.0, 20.0)

    private fun part(index: Int, start: Double, end: Double, status: PartStatus = PartStatus.DONE, size: Long? = 100L) =
        PartEntity(
            id = "p$index", jobId = "job", index = index, name = "film.part00$index.mkv", startSec = start, endSec = end,
            sizeBytes = size, status = status
        )

    private val one = part(1, 0.0, 10.0)
    private val two = part(2, 10.0, 20.0)

    private fun keep(vararg parts: PartEntity, duration: Double = 30.0, sizeOf: (PartEntity) -> Long? = { 100L }) =
        FinishedParts.toKeep(parts.toList(), cuts, duration, sizeOf)

    @Test
    fun `finished parts are kept and unfinished ones are not`() {
        val stopped = part(3, 20.0, 30.0, PartStatus.RUNNING, size = null)
        assertEquals(mapOf(1 to one, 2 to two), keep(one, two, stopped))
        assertEquals(emptyMap<Int, PartEntity>(), keep(stopped))
    }

    @Test
    fun `a part whose file is gone or changed is made again`() {
        assertEquals(mapOf(2 to two), keep(one, two) { if (it == one) null else 100L })
        assertEquals(mapOf(1 to one), keep(one, two) { if (it == two) 99L else 100L })
    }

    @Test
    fun `a part without a known size is made again`() {
        assertEquals(mapOf(1 to one), keep(one, part(2, 10.0, 20.0, size = null)))
        assertEquals(mapOf(1 to one), keep(one, part(2, 10.0, 20.0, size = 0L)) { it.sizeBytes })
    }

    @Test
    fun `nothing is kept when the video was replaced by another one`() {
        assertEquals(emptyMap<Int, PartEntity>(), keep(one, part(2, 10.0, 21.5)))
        assertEquals(emptyMap<Int, PartEntity>(), keep(one, two, part(3, 20.0, 30.0), duration = 45.0))
        assertEquals(emptyMap<Int, PartEntity>(), keep(one, two, part(4, 30.0, 40.0)))
    }
}

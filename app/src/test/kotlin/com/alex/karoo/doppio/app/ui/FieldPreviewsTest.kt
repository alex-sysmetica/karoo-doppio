package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.values.ZoneRides
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The parts of the previews that need no Android: the fallback plan and the cache. */
class FieldPreviewsTest {
    @Test
    fun aPlanThatWorksIsTaken() {
        val logged = mutableListOf<Throwable>()
        val plan = SafePreview.plan("spec", { "plan of $it" }, { "safe plan of $it" }, logged::add)
        assertEquals("plan of spec", plan)
        assertEquals(emptyList<Throwable>(), logged)
    }

    @Test
    fun aPlanThatThrowsFallsBackWithOneLogLine() {
        val logged = mutableListOf<Throwable>()
        val failing: (String) -> String = { error("no fit") }
        val plan = SafePreview.plan("spec", failing, { "safe plan of $it" }, logged::add)
        assertEquals("safe plan of spec", plan)
        assertEquals(listOf("no fit"), logged.map { it.message })
    }

    @Test
    fun theCacheKeepsTheLastUsed() {
        val cache = PreviewCache<Int, String>(3)
        (1..3).forEach { cache[it] = "frame $it" }
        assertEquals("frame 1", cache[1])
        cache[4] = "frame 4"
        // 2 was used least lately: 1 was read after it.
        assertNull(cache[2])
        assertEquals("frame 1", cache[1])
        assertEquals("frame 3", cache[3])
        assertEquals("frame 4", cache[4])
        assertEquals(3, cache.count)
    }

    /** What is new in Heart rate shows the field in two sizes, both on a ride: one round plans. */
    @Test
    fun twoRidesOfAPageArePlannedOnce() {
        for (kind in ZoneKind.entries) {
            val cache = PreviewCache<Pair<String, Int>, String>(FieldPreviews.CACHED_FRAMES)
            val rides = ZoneRides.of(kind).indices.flatMap { listOf("wide" to it, "half" to it) }
            val page = List(40) { "still" to it } + rides
            fun planned() = page.count { shot ->
                (cache[shot] == null).also { isNew -> if (isNew) cache[shot] = "frame" }
            }
            assertEquals("$kind", page.size, planned())
            repeat(2) { assertEquals("$kind", 0, planned()) }
        }
    }
}

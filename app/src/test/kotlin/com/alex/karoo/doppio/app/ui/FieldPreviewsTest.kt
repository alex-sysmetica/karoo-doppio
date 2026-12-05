package com.alex.karoo.doppio.app.ui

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
    fun aLayoutNotBuiltYetFallsBackToo() {
        val logged = mutableListOf<Throwable>()
        val missing: (String) -> String = { TODO("an extra") }
        assertEquals("safe", SafePreview.plan("spec", missing, { "safe" }, logged::add))
        assertEquals(1, logged.size)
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
}

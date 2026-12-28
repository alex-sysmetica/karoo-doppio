package com.alex.karoo.doppio.app.core.home

import com.alex.karoo.doppio.app.core.home.HomeWorldParityTest.Companion.sha256
import com.alex.karoo.doppio.app.core.home.gen.HomeWorldGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The draw list is the design's to the 1/64 px: every item, its frame, its place, its scale, its
 * rotors' hubs and its front, at the moments the exporter drew.
 */
class HomeFrameParityTest {

    @Test
    fun theStillIsTheDesignsItemByItem() {
        val w = HomeWorld(HomeSpec.shipped, 1)
        assertEquals(
            HomeWorldGen.STILL.joinToString("\n"),
            lines(HomeFrame(w).visible(0.0)).joinToString("\n"),
        )
    }

    @Test
    fun everyFrameDrawsTheSameItems() {
        val bad = ArrayList<String>()
        for (f in HomeWorldGen.FRAMES) {
            val w = HomeWorld(HomeSpec.shipped, f.seed)
            w.advance(Math.floor(f.road), Int.MAX_VALUE)
            val l = lines(HomeFrame(w).visible(f.road))
            if (sha256(l.joinToString("\n")) != f.digest) bad.add(
                "seed ${f.seed} at ${f.road}: ${l.size} items (want ${f.items})",
            )
        }
        assertEquals(bad.joinToString("\n"), 0, bad.size)
    }

    @Test
    fun aSecondFrameMovesTheSameItems() {
        // The items are kept and moved: a later call at the same road gives the same lines.
        val w = HomeWorld(HomeSpec.shipped, 3)
        val frame = HomeFrame(w)
        w.advance(9000.0, Int.MAX_VALUE)
        val a = lines(frame.visible(9000.0))
        frame.visible(9100.25)
        assertEquals(a, lines(frame.visible(9000.0)))
    }

    /** At night pieces beside the picture join the list, for their light; the rest stays as is. */
    @Test
    fun aFrameThatReachesFurtherHasTheSameItemsInTheSameOrder() {
        var more = 0
        for (seed in 1..3) {
            val w = HomeWorld(HomeSpec.shipped, seed)
            val frame = HomeFrame(w)
            val wide = HomeFrame(w, 60)
            for (road in 0..10 * 60 * 200 step 50) {
                w.advance(road.toDouble(), Int.MAX_VALUE)
                val day = lines(frame.visible(road.toDouble()))
                val night = lines(wide.visible(road.toDouble()))
                val known = day.toSet()
                assertEquals("seed $seed at $road", day, night.filter { it in known })
                assertTrue("${night.size} draws", night.size <= 80)
                more += night.size - day.size
            }
        }
        assertTrue("nothing joins", more > 0)
    }

    companion object {
        private fun q64(v: Double) = Math.round(v * 64)

        /** The exporter's line per item. */
        fun lines(items: List<HomeFrame.Item>): List<String> = items.map { it ->
            val z = Math.round(it.z * 1000)
            val flip = if (it.flip) 1 else 0
            val frame = it.frameKey ?: "-"
            val s = StringBuilder("${it.layer} ${it.key} $frame ${q64(it.x)} ${q64(it.y)} $z $flip")
            if (it.layer == "cityGround") s.append(" b ${q64(it.bend)}")
            if (it.layer == "land") s.append(" a ${Math.round(it.alpha * 1000)}")
            it.rotors?.forEach { r -> s.append(" r ${r.key} ${q64(r.x)} ${q64(r.y)}") }
            it.front?.let { f -> s.append(" f ${f.key} ${q64(f.x)} ${q64(f.y)}") }
            s.toString()
        }
    }
}

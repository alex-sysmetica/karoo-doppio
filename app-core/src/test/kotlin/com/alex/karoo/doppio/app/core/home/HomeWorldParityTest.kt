package com.alex.karoo.doppio.app.core.home

import com.alex.karoo.doppio.app.core.home.gen.HomeWorldGen
import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * This port builds the very world the design's engine builds: the same trace (one line per
 * stretch and placement) for every seed the exporter rode, to the byte.
 */
class HomeWorldParityTest {

    @Test
    fun theSpecIsTheOneTheDigestsWereMadeFrom() {
        assertEquals(HomeWorldGen.SPEC_HASH, sha256(HomeWorldGen.json()))
        assertEquals(2, HomeSpec.shipped.version)
    }

    @Test
    fun treeScalesMatchTheTable() {
        val spec = HomeSpec.shipped
        for (y2 in spec.treeZTable.indices) assertEquals(
            "y2 $y2",
            spec.treeZTable[y2],
            spec.treeZOf(y2),
        )
    }

    @Test
    fun everySeedBuildsTheSameWorld() {
        val bad = ArrayList<String>()
        for (p in HomeWorldGen.PARITY) {
            val w = HomeWorld(HomeSpec.shipped, p.seed, trace = true)
            w.advance(endOf(HomeWorldGen.PARITY_MINUTES), Int.MAX_VALUE)
            val got = sha256(w.trace.joinToString("\n"))
            if (got != p.digest || w.trace.size != p.lines) {
                bad.add("seed ${p.seed}: ${w.trace.size} lines (want ${p.lines})")
                dump("seed-${p.seed}.trace", w.trace)
            }
        }
        assertEquals(bad.joinToString("\n"), 0, bad.size)
    }

    @Test
    fun everyWayToVisitTheCitiesBuildsTheSameWorld() {
        val visits = mapOf(
            "all" to HomeWorld.Visit(all = true),
            "shown" to HomeWorld.Visit(
                first = listOf("lviv", "kyiv"),
                seen = listOf("warsaw", "tokyo"),
            ),
        )
        for (p in HomeWorldGen.SETTINGS) {
            val w = HomeWorld(HomeSpec.shipped, p.seed, true, visits.getValue(p.name))
            w.advance(endOf(HomeWorldGen.PARITY_MINUTES), Int.MAX_VALUE)
            val got = sha256(w.trace.joinToString("\n"))
            if (got != p.digest) dump("${p.name}-${p.seed}.trace", w.trace)
            assertEquals("${p.name}, seed ${p.seed}, ${w.trace.size} lines", p.digest, got)
        }
    }

    @Test
    fun aRideBuildsTheWorldAJumpBuilds() {
        // As the app rides: 60 frames a second, the per-road budget, then one unlimited advance.
        val p = HomeWorldGen.PARITY.first()
        val minutes = 20
        val ride = HomeWorld(HomeSpec.shipped, p.seed, trace = true)
        val frames = minutes * 60 * 60
        for (f in 0..frames) ride.advance(f * (200.0 / 60))
        ride.advance(endOf(minutes), Int.MAX_VALUE)
        val jump = HomeWorld(HomeSpec.shipped, p.seed, trace = true)
        jump.advance(endOf(minutes), Int.MAX_VALUE)
        assertEquals(jump.trace, ride.trace)
    }

    private fun endOf(minutes: Int): Double = Math.floor(
        Math.round(minutes * 60.0 * 60) * (200.0 / 60),
    )

    private fun dump(name: String, lines: List<String>) {
        val dir = File("build.nosync/home-parity").apply { mkdirs() }
        File(dir, name).writeText(lines.joinToString("\n"))
    }

    companion object {
        fun sha256(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
                .joinToString("") { "%02x".format(it) }
    }
}

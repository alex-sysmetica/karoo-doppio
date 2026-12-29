package com.alex.karoo.doppio.app.core.home

import com.alex.karoo.doppio.app.core.home.gen.HomeWorldGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the Home world promises the ride whatever the seed: the approved still at road 0, every
 * piece placed well before it shows, the same world for any budget, small and steady frames, and
 * hours of riding without a number running out.
 */
class HomeWorldTest {
    private val spec = HomeSpec.shipped

    @Test
    fun everySeedOpensOnTheStill() {
        val still = HomeWorldGen.STILL.joinToString("\n")
        for (seed in 1..1000) {
            val w = HomeWorld(spec, seed)
            w.advance(0.0)
            assertEquals(
                "seed $seed",
                still,
                HomeFrameParityTest.lines(HomeFrame(w).visible(0.0)).joinToString("\n"),
            )
        }
    }

    @Test
    fun everyPieceIsPlacedTwoSecondsBeforeItShows() {
        for (seed in 1..5) {
            var worst = Int.MAX_VALUE
            var firstFrame = true
            val w = HomeWorld(spec, seed, onPlace = { pl, road ->
                if (!firstFrame && pl.visIn - road < worst) worst = pl.visIn - road
            })
            ride(w, minutes = 30) { firstFrame = false }
            assertTrue(
                "seed $seed: a piece placed ${worst / spec.s.toDouble()} s before it shows",
                worst >= spec.lead,
            )
        }
    }

    @Test
    fun theWorldIsTheSameForAnyBudget() {
        val minutes = 15
        val end = minutes * 60 * 200.0
        for (seed in 1..3) {
            val want = HomeWorld(
                spec,
                seed,
                trace = true,
            ).also { it.advance(end, Int.MAX_VALUE) }.trace
            for (budget in intArrayOf(1, 8)) {
                val w = HomeWorld(spec, seed, trace = true)
                ride(w, minutes, budget)
                w.advance(end, Int.MAX_VALUE)
                assertEquals("seed $seed budget $budget", want, w.trace)
            }
        }
    }

    @Test
    fun framesStaySmall() {
        var draws = 0
        var walked = 0
        var live = 0
        var ahead = Int.MAX_VALUE
        for (seed in 1..5) {
            val w = HomeWorld(spec, seed)
            val frame = HomeFrame(w)
            ride(w, minutes = 30) { road ->
                draws = maxOf(draws, frame.visible(road).size)
                walked = maxOf(walked, frame.walked)
                live = maxOf(live, w.live)
                ahead = minOf(ahead, w.stretches.last().end - road.toInt())
            }
        }
        // Budgets: at most 72 draws (a city on its ground takes the most) and 160 placements
        // looked at a frame; the director at least 150 s ahead; the lanes hold some 700 pieces
        // (posts every 1.2 s over 4.5 min).
        assertTrue("draws $draws", draws <= 72)
        assertTrue("walked $walked", walked <= 160)
        assertTrue("ahead ${ahead / spec.s} s", ahead >= spec.ahead)
        assertTrue("live placements $live", live <= 1000)
        println("Home world: at most $draws draws, $walked walked a frame; $live placements live")
    }

    @Test
    fun stretchesFollowOneAnotherAsTheRulesSay() {
        for (seed in 1..20) {
            val w = HomeWorld(spec, seed)
            w.advance(60 * 60 * 200.0, Int.MAX_VALUE)
            val st = w.stretches
            assertEquals("village", st[0].kind)
            var cityTicks = 0L
            for (i in st.indices) {
                val s = st[i]
                // A city is as long as its passage; what comes before the first may be longer.
                val beforeFirst = st.take(i + 1).none { it.kind == "city" }
                val len = spec.len[s.kind]
                if (len != null) assertTrue(
                    "seed $seed stretch $i ${s.kind} ${s.end - s.start}",
                    s.end - s.start >= len[0] * spec.s &&
                        (beforeFirst || s.end - s.start <= len[1] * spec.s),
                )
                assertEquals("seed $seed stretch $i", s.kind == "city", len == null)
                // A city's own country leads to it and follows it, and is nowhere else.
                if (s.kind in spec.country) {
                    val city = if (s.role == "lead") st.getOrNull(i + 1) else st[i - 1]
                    if (city != null) assertEquals("seed $seed", s.kind, city.own)
                }
                if (i > 0) {
                    assertEquals(st[i - 1].end, s.start)
                    if (s.kind == "mountain") assertEquals(
                        "seed $seed: a mountain after ${st[i - 1].kind}",
                        "open",
                        st[i - 1].kind,
                    )
                    if (s.kind == "city") assertTrue(
                        "seed $seed: a city before 70 s",
                        s.start >= spec.cityFirst,
                    )
                }
                if (s.kind == "city") cityTicks += s.end - s.start
            }
            val share = cityTicks.toDouble() / st.last().end
            assertTrue("seed $seed: city share $share", share in 0.2..0.5)
            for ((id, lane) in w.lanes) {
                for (j in 1 until lane.size) assertTrue(
                    "seed $seed: $id out of order",
                    lane[j - 1].tp <= lane[j].tp,
                )
                for (p in lane) if (!p.flags.contains("open")) assertTrue(
                    "seed $seed: ${p.key} in view at road 0",
                    p.visIn >= 1,
                )
            }
        }
    }

    @Test
    fun everyCityComesOnceBeforeAnyComesAgain() {
        for (seed in 1..10) {
            val w = HomeWorld(spec, seed)
            w.advance(3 * 60 * 60 * 200.0, Int.MAX_VALUE)
            val met = w.stretches.mapNotNull { it.city }
            assertTrue("seed $seed: ${met.size} cities", met.size > spec.cities.size)
            assertEquals(spec.cities.size, met.take(spec.cities.size).toSet().size)
            for (i in 1 until met.size) assertTrue("seed $seed", met[i] != met[i - 1])
        }
    }

    /** Today's mountains and the Dolomites, one after the other; either may come first. */
    @Test
    fun theMountainsTakeTurns() {
        val places = spec.turns.getValue("mountain").map { it.first }
        assertEquals(listOf("mountain", "rock"), places)
        val first = mutableSetOf<String>()
        for (seed in 1..20) {
            val w = HomeWorld(spec, seed)
            w.advance(2 * 60 * 60 * 200.0, Int.MAX_VALUE)
            val met = w.stretches.filter { it.kind == "mountain" }.map { it.place }
            assertTrue("seed $seed: $met", met.size > 1)
            for (i in 1 until met.size) assertTrue("seed $seed: $met", met[i] != met[i - 1])
            first += met[0]
        }
        assertEquals(places.toSet(), first)
    }

    @Test
    fun aRideBeginsWithTheCityAskedForAndSkipsTheOnesJustSeen() {
        val seen = spec.cities.map { it.id }.take(12)
        for (seed in 1..20) {
            val first = HomeWorld(spec, seed, visit = HomeWorld.Visit(first = listOf("lviv")))
            first.advance(10 * 60 * 200.0, Int.MAX_VALUE)
            assertEquals("lviv", first.stretches.firstNotNullOf { it.city })
            val fresh = HomeWorld(spec, seed, visit = HomeWorld.Visit(seen = seen))
            fresh.advance(10 * 60 * 200.0, Int.MAX_VALUE)
            assertTrue(fresh.stretches.firstNotNullOf { it.city } !in seen)
        }
    }

    @Test
    fun everyPieceOnScreenIsInAPackAskedForInTime() {
        for (all in listOf(false, true)) for (seed in 1..3) {
            val w = HomeWorld(spec, seed, visit = HomeWorld.Visit(all = all))
            val frame = HomeFrame(w)
            var asked = emptySet<String>()
            ride(w, minutes = 60, budget = Int.MAX_VALUE, fps = 4) { road ->
                for (it in frame.visible(road)) {
                    val pack = spec.pieces.getOrNull(it.frame)?.pack ?: continue
                    assertTrue("${it.key} at $road", pack == "more" || pack in asked)
                }
                asked = w.packsFor(road, 5)
            }
        }
    }

    /** KE-208: with no time ahead, so the page of a city is asked for as long as any of it shows. */
    @Test
    fun thePageOfACityIsAskedForWhileAnyOfItShows() {
        for (seed in 1..12) {
            val w = HomeWorld(spec, seed)
            val frame = HomeFrame(w)
            ride(w, minutes = 40, budget = Int.MAX_VALUE, fps = 4) { road ->
                val asked = w.packsFor(road, 0)
                for (it in frame.visible(road)) {
                    val pack = spec.pieces.getOrNull(it.frame)?.pack ?: continue
                    assertTrue("seed $seed: ${it.key} at $road", pack == "more" || pack in asked)
                }
            }
        }
    }

    @Test
    fun sixHoursOfRidingNeedsLongsAndKeepsTheWorldSmall() {
        val w = HomeWorld(spec, 7, trace = true)
        var x0qMax = 0L
        var live = 0
        val step = 60 * 200.0
        var road = 0.0
        while (road <= 6 * 60 * 60 * 200.0) {
            w.advance(road, Int.MAX_VALUE)
            live = maxOf(live, w.live)
            for (lane in w.lanes.values) for (p in lane) x0qMax = maxOf(x0qMax, p.x0q)
            road += step
        }
        // q values pass 2^31 within the first hour: an Int would have wrapped.
        assertTrue("x0q $x0qMax", x0qMax > Int.MAX_VALUE)
        assertTrue("live placements $live", live <= 1000)
        assertTrue("planned to ${w.frontier}", w.frontier > 6 * 60 * 60 * 200)
        val frame = HomeFrame(w)
        val items = frame.visible(road - step)
        assertTrue(items.all { !it.x.isNaN() && !it.y.isNaN() })
    }

    @Test
    fun planningIsCheapPerFrame() {
        val w = HomeWorld(spec, 11)
        val times = ArrayList<Long>()
        var first = true
        ride(w, minutes = 20, time = { ns -> if (first) first = false else times.add(ns) })
        times.sort()
        val avg = times.average() / 1e6
        val p99 = times[(times.size * 0.99).toInt()] / 1e6
        val max = times.last() / 1e6
        val line = "Home world planning on this JVM: mean %.4f ms, p99 %.4f ms, max %.3f ms"
        println(line.format(avg, p99, max))
        // Loose on a shared CI machine; the Karoo is measured on the device.
        assertTrue("mean $avg ms", avg < 0.5)
    }

    /** Rides [minutes] at [fps] frames a second, the per-road budget unless [budget]. */
    private fun ride(
        w: HomeWorld,
        minutes: Int,
        budget: Int? = null,
        time: ((Long) -> Unit)? = null,
        fps: Int = 60,
        each: (Double) -> Unit = {},
    ) {
        val frames = minutes * 60 * fps
        for (f in 0..frames) {
            val road = f * (200.0 / fps)
            val t0 = System.nanoTime()
            w.advance(road, budget)
            time?.invoke(System.nanoTime() - t0)
            each(road)
        }
    }
}

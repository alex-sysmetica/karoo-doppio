package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.Reading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ASCENT TO POI and DESCENT TO POI: the rises and the drops of the route's profile. */
class ClimbToPoiTest {
    /** Up, a dip, up to a top, down, and up again. */
    private val profile = listOf(
        0.0 to 100.0,
        10_000.0 to 300.0,
        20_000.0 to 200.0,
        25_000.0 to 260.0,
        30_000.0 to 240.0,
        40_000.0 to 400.0,
    )

    private fun at(
        riderM: Double,
        poiM: Double,
        points: List<Pair<Double, Double>> = profile,
        reversed: Boolean = false,
    ): DerivedInputs = poiInputs(
        poiNav(pois = listOf(poiM), profile = points, reversed = reversed),
        poiDestination(leftM = 80 * POI_KM - riderM),
    )

    private fun assertClimb(ascent: Double, descent: Double, i: DerivedInputs, what: String = "") {
        assertPoiLive(ascent, PoiCalcs.ASCENT_TO_POI, i, "ascent $what")
        assertPoiLive(descent, PoiCalcs.DESCENT_TO_POI, i, "descent $what")
    }

    private fun assertNoClimb(i: DerivedInputs, what: String = "") {
        assertEquals("ascent $what", poiNone, PoiCalcs.ASCENT_TO_POI.compute(i))
        assertEquals("descent $what", poiNone, PoiCalcs.DESCENT_TO_POI.compute(i))
    }

    /** From 250 m: 50 down, 60 up, 20 down, 80 up to 320 m. Each end is inside a step. */
    @Test
    fun everyRiseAndEveryDropCountsWithTheEndsOnTheirLines() {
        assertClimb(140.0, 70.0, at(15_000.0, 35_000.0))
    }

    @Test
    fun bothEndsCanLieInOneStep() {
        assertClimb(36.0, 0.0, at(21_000.0, 24_000.0), "up")
        assertClimb(0.0, 40.0, at(12_000.0, 16_000.0), "down")
    }

    @Test
    fun aPointExactlyAtAnEndCountsOnce() {
        assertClimb(60.0, 20.0, at(20_000.0, 30_000.0), "both ends")
        assertClimb(60.0, 10.0, at(20_000.0, 27_500.0), "the rider")
        assertClimb(60.0, 70.0, at(15_000.0, 30_000.0), "the POI")
        assertClimb(420.0, 120.0, at(0.0, 40_000.0), "the whole profile")
    }

    /** The next pass counts, not the first one of the list. */
    @Test
    fun aPoiThatTheRoutePassesTwiceIsTheNextPass() {
        val i = poiInputs(
            poiNav(pois = listOf(10_000.0, 30_000.0), profile = profile),
            poiDestination(leftM = 80 * POI_KM - 20_000.0),
        )
        assertClimb(60.0, 20.0, i)
        val twice = poiInputs(
            poiNav(pois = listOf(30_000.0, 30_000.0), profile = profile),
            poiDestination(leftM = 80 * POI_KM - 20_000.0),
        )
        assertClimb(60.0, 20.0, twice, "one spot")
    }

    /** Two points at one distance: a step without a length. */
    @Test
    fun aWallInTheProfileCountsOnceAndDividesNothing() {
        val wall = listOf(0.0 to 100.0, 20_000.0 to 100.0, 20_000.0 to 130.0, 40_000.0 to 130.0)
        assertClimb(30.0, 0.0, at(10_000.0, 30_000.0, wall), "between the ends")
        assertClimb(0.0, 0.0, at(20_000.0, 30_000.0, wall), "at the rider")
        assertClimb(0.0, 0.0, at(10_000.0, 20_000.0, wall), "at the POI")
    }

    @Test
    fun aLevelProfileIsZeroNotNoData() {
        val level = listOf(0.0 to 100.0, 80_000.0 to 100.0)
        val i = at(10_000.0, 30_000.0, level)
        assertEquals(Reading.Live(0.0), PoiCalcs.ASCENT_TO_POI.compute(i))
        assertEquals(Reading.Live(0.0), PoiCalcs.DESCENT_TO_POI.compute(i))
    }

    @Test
    fun aProfileThatDoesNotCoverBothEndsIsNoData() {
        val cases = mapOf(
            "the POI past the end" to at(20_000.0, 41_000.0),
            "both past the end" to at(50_000.0, 60_000.0),
            "the rider before the start" to at(10_000.0, 30_000.0, profile.drop(2)),
            "no profile" to at(20_000.0, 30_000.0, emptyList()),
            "one point" to at(20_000.0, 30_000.0, listOf(25_000.0 to 260.0)),
            "one point at both ends" to at(25_000.0, 25_000.0, listOf(25_000.0 to 260.0)),
        )
        for ((case, i) in cases) {
            assertNoClimb(i, case)
            assertEquals(case, Reading.Live::class, PoiCalcs.TO_POI.compute(i)::class)
        }
    }

    /** The profile is in tenths of a metre, the route's length and the POI are not. */
    @Test
    fun aPoiAtTheRoutesEndCountsThoughTheProfileIsRounded() {
        assertClimb(160.0, 0.0, at(30_000.0, 40_000.05), "the end")
        assertNoClimb(at(30_000.0, 40_000.2), "past the end")
        assertClimb(200.0, 0.0, at(-0.05, 10_000.0), "the start")
        assertNoClimb(at(-0.2, 10_000.0), "before the start")
    }

    @Test
    fun withoutTheWayToThePoiThereIsNoClimb() {
        assertNoClimb(at(15_000.0, 35_000.0, reversed = true), "reversed")
        assertNoClimb(at(36_000.0, 35_000.0), "past the POI")
        assertClimb(0.0, 0.0, at(35_040.0, 35_000.0), "just past the POI")
    }

    /** Map heights go up and down by a metre or so on a road that a rider calls flat. */
    @Test
    fun aRoadThatOnlyShakesHasNoClimb() {
        assertEquals(2.0, PoiCalcs.TURN_M, 0.0)
        val flat = (0..40).map { it * 1_000.0 to 100.0 + if (it % 2 == 0) 0.0 else 1.9 }
        assertClimb(0.0, 0.0, at(0.0, 40_000.0, flat))
        assertClimb(0.0, 0.0, at(500.0, 39_500.0, flat))
    }

    /** Each step is small, and so are the dips: the climb between its foot and its top counts. */
    @Test
    fun aLongGentleClimbCountsWhole() {
        val gentle = (0..400).map { it * 100.0 to 100.0 + it * 0.1 }
        assertClimb(40.0, 0.0, at(0.0, 40_000.0, gentle), "smooth")
        // The last top is 1.4 m above the end.
        val shaking = gentle.mapIndexed { k, (m, h) -> m to h + if (k % 2 == 0) 0.0 else 1.5 }
        assertClimb(41.4, 0.0, at(0.0, 40_000.0, shaking), "shaking")
    }

    /** A dip of 2 m counts for both sums, one of less for none. */
    @Test
    fun aTurnCountsFromTwoMetresOn() {
        fun dip(by: Double) = listOf(
            0.0 to 100.0, 10_000.0 to 120.0, 20_000.0 to 120.0 - by, 30_000.0 to 140.0,
        )
        assertClimb(42.0, 2.0, at(0.0, 30_000.0, dip(2.0)))
        assertClimb(40.0, 0.0, at(0.0, 30_000.0, dip(1.9)))
        // The same on a way down.
        val down = dip(2.0).map { (m, h) -> m to -h }
        assertClimb(2.0, 42.0, at(0.0, 30_000.0, down))
    }

    @Test
    fun anotherTurnCanBeAskedFor() {
        val points = listOf(0.0 to 0.0, 1.0 to 5.0, 2.0 to 3.0, 3.0 to 0.0, 4.0 to 2.5, 5.0 to 1.0)
        fun climb(up: Boolean, turnM: Double) = PoiCalcs.climbOn(points, 0.0, 5.0, up, turnM)!!
        assertEquals(7.5, climb(up = true, turnM = 0.0), 0.0)
        assertEquals(6.5, climb(up = false, turnM = 0.0), 0.0)
        assertEquals(5.0, climb(up = true, turnM = 3.0), 0.0)
        assertEquals(5.0, climb(up = false, turnM = 3.0), 0.0)
        assertNull(PoiCalcs.climbOn(points, 0.0, 6.0, up = true, turnM = 3.0))
    }

    /** On the way to a point the profile is that way's: it ends at the point. */
    @Test
    fun theClimbToAPointOnTheWayIsTheEndOfItsOwnProfile() {
        fun to(leftM: Double, points: List<Pair<Double, Double>> = profile) = poiInputs(
            poiNav(
                NavKind.DESTINATION, null, pois = emptyList(), profile = points, onTheWay = true,
            ),
            poiDestination(leftM, state = 1.0),
        )
        assertClimb(160.0, 0.0, to(leftM = 10_000.0))
        assertClimb(420.0, 120.0, to(leftM = 40_000.0))
        assertClimb(420.0, 120.0, to(leftM = 40_300.0), "a little further than the profile")
        assertClimb(0.0, 0.0, to(leftM = 0.0), "there")
        assertNoClimb(to(leftM = 10_000.0, points = emptyList()), "no profile yet")
    }
}

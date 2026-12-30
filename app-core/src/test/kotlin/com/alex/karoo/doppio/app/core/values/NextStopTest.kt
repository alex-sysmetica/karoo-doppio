package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.values.NextStop.Side
import com.alex.karoo.doppio.app.core.values.NextStop.Side.DESTINATION
import com.alex.karoo.doppio.app.core.values.NextStop.Side.POI
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Whether a POI is next or the destination (KE-210), on a route of 80 km with POIs at 15 km and
 * 32.6 km.
 */
class NextStopTest {
    private val stop = NextStop()

    @Test
    fun thePoiIsNextUntilTheLastOneIsReached() {
        assertEquals("no route", POI, stop.take(NONE, null))
        assertEquals("no place yet", POI, stop.take(ROUTE, null))
        assertEquals("the start", POI, stop.take(ROUTE, 0.0))
        assertEquals("the first POI is not the last", POI, stop.take(ROUTE, 15_100.0))
        assertEquals("21 m before the last one", POI, stop.take(ROUTE, 32_579.0))
        assertEquals("20 m before it", DESTINATION, stop.take(ROUTE, 32_580.0))
        assertEquals("far on", DESTINATION, stop.take(ROUTE, 70_000.0))
    }

    /** A place on the route shakes while the rider stands: by 23 m on a recorded stop. */
    @Test
    fun aStopAtTheLastPoiDoesNotTurnItToAndFro() {
        val places = listOf(32_560.0, 32_581.0, 32_579.0, 32_621.0, 32_598.0, 32_560.0, 32_550.0)
        assertEquals("PDDDDDD", sides(ROUTE, places))
        assertEquals("the rider turned round", POI, stop.take(ROUTE, 32_549.0))
    }

    /** Off the route the place is where the way back ends, and that place can jump. */
    @Test
    fun aWayBackThatEndsNowBeforeAndNowAfterThePoiTurnsOnce() {
        val ends = listOf(32_400.0, 32_680.0, 32_580.0, 32_680.0, 32_580.0)
        assertEquals("PDDDD", sides(ROUTE, ends))
    }

    @Test
    fun aWayWithoutPoisLeadsToTheDestinationAtOnce() {
        val ways = listOf(
            ROUTE.copy(poiDistancesM = emptyList()), ROUTE.copy(reversed = true), PLACE,
        )
        for (way in ways) assertEquals("$way", DESTINATION, NextStop().take(way, null))
    }

    /** The Karoo says that there is a route a moment before Doppio knows its POIs. */
    @Test
    fun poisThatComeAfterTheirRouteCount() {
        assertEquals(DESTINATION, stop.take(ROUTE.copy(poiDistancesM = emptyList()), null))
        assertEquals(POI, stop.take(ROUTE, null))
    }

    /** A gap, or a new way: a number that is missing says nothing about the POIs. */
    @Test
    fun withoutAPlaceTheSideStays() {
        val places = listOf(9_000.0, null, 30_000.0, 32_600.0, null, 33_000.0)
        assertEquals("PPPDDD", sides(ROUTE, places))
        assertEquals("the route ended", DESTINATION, stop.take(NONE, null))
        assertEquals("another one", POI, stop.take(OTHER, null))
    }

    @Test
    fun aPlaceChosenOnTheWayIsAPoi() {
        sides(ROUTE, listOf(9_000.0, 33_000.0))
        val shared = PLACE.copy(onTheWay = true)
        for (at in listOf("on the way", "there")) assertEquals(at, POI, stop.take(shared, null))
        assertEquals("the route again, no place yet", POI, stop.take(ROUTE, null))
        assertEquals("past its last POI", DESTINATION, stop.take(ROUTE, 33_100.0))
    }

    /** Left in its last kilometre: the finish is still what comes next. */
    @Test
    fun theLastStretchComesBackAfterAPlaceOnTheWay() {
        val shared = PLACE.copy(onTheWay = true)
        val back = NavSnapshot.WayBack(300.0, listOf(79_400.0))
        for (leftM in listOf(78_500.0, 79_100.0, 79_300.0, 79_850.0)) {
            val stop = NextStop()
            for (at in listOf(30_000.0, 60_000.0, leftM)) stop.take(ROUTE, at)
            stop.take(shared, null)
            // The Karoo says that there is a route a moment before Doppio knows its POIs.
            stop.take(ROUTE.copy(poiDistancesM = emptyList()), null)
            assertEquals("$leftM, no place yet", POI, stop.take(ROUTE, null))
            val home = ROUTE.copy(wayBack = back)
            assertEquals("$leftM, the way back", DESTINATION, stop.take(home, 79_400.0))
        }
    }

    /**
     * The way back can end at the finish, or in the last kilometre for a rider who left the route
     * long before that. Or the place itself is at the finish, and there is no way back.
     */
    @Test
    fun aWayBackToTheFinishCountsAtOnce() {
        val shared = PLACE.copy(onTheWay = true)
        for ((leftM, endM) in listOf(78_800 to 80_000, 48_000 to 80_000, 24_000 to 79_400)) {
            for (way in listOf(ROUTE.copy(wayBack = back(endM)), ROUTE)) {
                // With no way back, half a route further on is no place to believe at once.
                if (way == ROUTE && leftM < 40_000) continue
                val stop = NextStop()
                for (at in 12_000..leftM step 400) stop.take(ROUTE, at.toDouble())
                stop.take(shared, null)
                assertEquals("$leftM to $endM", POI, stop.take(ROUTE, null))
                assertEquals("$leftM to $endM", DESTINATION, stop.take(way, endM.toDouble()))
            }
        }
    }

    /** Once a place on the route counted, the very end is far from there again. */
    @Test
    fun theEndIsBelievedOnlyWhenTheRouteComesBackThere() {
        val late = ROUTE.copy(poiDistancesM = listOf(79_990.0))
        sides(late, listOf(30_000.0, 50_000.0))
        stop.take(PLACE.copy(onTheWay = true), null)
        assertEquals("PPP", sides(late, listOf(null, 50_100.0, 80_000.0)))
    }

    private fun back(endM: Int) = NavSnapshot.WayBack(300.0, listOf(endM.toDouble()))

    /** The way back to a loop's start is none to its end, also after a place on the way. */
    @Test
    fun aLoopThatWasHardlyBegunComesBackAtItsStart() {
        val toStart = ROUTE.copy(wayBack = NavSnapshot.WayBack(300.0, listOf(0.0, 80_000.0)))
        stop.take(ROUTE, 3_000.0)
        stop.take(PLACE.copy(onTheWay = true), null)
        assertEquals(POI, stop.take(toStart, 79_900.0))
    }

    // The start of a loop, which the Karoo can take for its end.

    @Test
    fun theEndOfALoopIsNotBelievedAtItsStart() {
        assertEquals("the end first", "PPP", sides(ROUTE, listOf(80_000.0, 80_000.0, 5.0)))
        val counted = NextStop()
        assertEquals("the start first", POI, counted.take(ROUTE, 10.0))
        assertEquals(POI, counted.take(ROUTE, 80_000.0))
    }

    /** The Karoo may count the start as the last metres: then the place runs from the end back. */
    @Test
    fun theLastMetresOfALoopAreNotBelievedAtItsStart() {
        val back = (0..60).map { 80_000.0 - 7 * it } + 430.0
        assertEquals("P".repeat(back.size), sides(ROUTE, back))
    }

    /** A rider can join a route far on. The place counts once they ride on from there. */
    @Test
    fun aPlaceFarOnCountsAfter200Metres() {
        assertEquals("PPD", sides(ROUTE, listOf(60_000.0, 60_199.0, 60_200.0)))
    }

    /** A way back can leave out the last POI. Its end stands still on the way there. */
    @Test
    fun theEndOfAWayBackCountsAtOnceHoweverFarOnItIs() {
        val cut = ROUTE.copy(wayBack = NavSnapshot.WayBack(6_000.0, listOf(70_000.0)))
        assertEquals(POI, stop.take(ROUTE, 20_000.0))
        assertEquals(DESTINATION, stop.take(cut, 70_000.0))
        val home = ROUTE.copy(wayBack = NavSnapshot.WayBack(8_000.0, listOf(79_500.0)))
        val cutShort = NextStop()
        assertEquals(POI, cutShort.take(ROUTE, 20_000.0))
        assertEquals("the way home", DESTINATION, cutShort.take(home, 79_500.0))
        val toStart = ROUTE.copy(wayBack = NavSnapshot.WayBack(300.0, listOf(0.0, 80_000.0)))
        assertEquals("but not at a loop's start", POI, NextStop().take(toStart, 79_900.0))
        val again = NextStop()
        again.take(ROUTE, 3_000.0)
        again.take(NONE, null)
        assertEquals("nor when it is loaded again there", POI, again.take(toStart, 79_900.0))
    }

    /** `NotAvailable` puts the rider at the end: true only in the last stretch of the route. */
    @Test
    fun theEndCountsOnlyNearTheEnd() {
        val late = ROUTE.copy(poiDistancesM = listOf(79_990.0))
        sides(late, listOf(30_000.0, 50_000.0))
        assertEquals("30 km before it", POI, stop.take(late, 80_000.0))
        assertEquals("2 km", "PPP", sides(late, listOf(70_000.0, 78_000.0, 80_000.0)))
        assertEquals("500 m", "PD", sides(late, listOf(79_500.0, 80_000.0)))
        val short = ROUTE.copy(routeDistanceM = 900.0, poiDistancesM = listOf(400.0))
        assertEquals("a route shorter than that stretch", POI, NextStop().take(short, 900.0))
    }

    /** Whatever the last metres said before it, the very end is no place at the start of a loop. */
    @Test
    fun theEndNeverCountsAsRiddenOnTo() {
        assertEquals("PPP", sides(ROUTE, listOf(79_700.0, 79_650.0, 80_000.0)))
    }

    /** The last place is one of its own route only. */
    @Test
    fun anotherLoopStartsAtItsStart() {
        sides(ROUTE, listOf(30_000.0, 45_000.0))
        assertEquals("PP", sides(OTHER, listOf(49_990.0, 50_000.0)))
    }

    /** A loop is rarely ridden to its last metre. */
    @Test
    fun aLoopThatWasNearlyFinishedStartsAtItsStart() {
        sides(ROUTE, listOf(30_000.0, 60_000.0, 79_990.0))
        stop.take(NONE, null)
        assertEquals(POI, stop.take(ROUTE, 80_000.0))
    }

    @Test
    fun theSameRouteLoadedAgainGoesOnFromItsLastPlace() {
        sides(ROUTE, listOf(10_000.0, 32_600.0, 45_000.0))
        assertEquals(DESTINATION, stop.take(NONE, null))
        assertEquals("no place yet", POI, stop.take(ROUTE, null))
        assertEquals("55 km is no jump from 45", DESTINATION, stop.take(ROUTE, 55_000.0))
    }

    @Test
    fun aRideThatStartsOnAFinishedLoopStartsAtItsStart() {
        sides(ROUTE, listOf(30_000.0, 60_000.0, 80_000.0))
        assertEquals(DESTINATION, stop.side)
        stop.startAnew()
        assertEquals(POI, stop.take(ROUTE, 80_000.0))
    }

    /** The first letters of the sides at [places], one after the other. */
    private fun sides(way: NavSnapshot, places: List<Double?>): String =
        places.joinToString("") { stop.take(way, it).letter() }

    private fun Side.letter() = name.take(1)

    private companion object {
        val ROUTE =
            NavSnapshot(NavKind.ROUTE, 80_000.0, false, listOf(15_000.0, 32_600.0), target = 1)
        val OTHER = NavSnapshot(NavKind.ROUTE, 50_000.0, false, listOf(20_000.0), target = 2)
        val PLACE = NavSnapshot(NavKind.DESTINATION, null, false, emptyList(), target = 3)
        val NONE = NavSnapshot(NavKind.IDLE, null, false, emptyList())
    }
}

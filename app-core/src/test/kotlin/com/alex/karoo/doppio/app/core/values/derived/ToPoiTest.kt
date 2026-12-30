package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.format.Shown
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot.WayBack
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.Why
import java.time.ZoneOffset.UTC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** TO POI, and what all five POI values share: their inputs, their units, their open cases. */
class ToPoiTest {
    private fun toPoi(i: DerivedInputs): Reading = PoiCalcs.TO_POI.compute(i)

    /** The rider, so far along the route of 80 km. */
    private fun riderAt(m: Double, pois: List<Double>): DerivedInputs =
        poiInputs(poiNav(pois = pois), poiDestination(leftM = 80 * POI_KM - m))

    @Test
    fun theDistanceToTheNextPoiAlongTheRoute() {
        assertPoiLive(12.6 * POI_KM, PoiCalcs.TO_POI, poiInputs())
    }

    @Test
    fun theRidersDistanceIsTheRouteWithoutWhatIsLeftOfIt() {
        assertEquals(20 * POI_KM, PoiCalcs.RIDER_DISTANCE_M(80 * POI_KM, 60 * POI_KM), 0.0)
        val left = poiInputs(destination = poiDestination(leftM = 50 * POI_KM))
        assertPoiLive(2.6 * POI_KM, PoiCalcs.TO_POI, left)
        assertPoiLive(5 * POI_KM, PoiCalcs.TO_POI, poiInputs(poiNav(routeM = 70 * POI_KM)))
    }

    /** A route out and back passes the POI at 15 km again at 65 km. */
    @Test
    fun thePoiOfAnOutAndBackIsNextAgainAfterItWasPassed() {
        val pois = listOf(15 * POI_KM, 65 * POI_KM)
        assertPoiLive(5 * POI_KM, PoiCalcs.TO_POI, riderAt(10 * POI_KM, pois))
        assertPoiLive(45 * POI_KM, PoiCalcs.TO_POI, riderAt(20 * POI_KM, pois))
    }

    /** Two POIs at one spot, or one that the list holds twice, are passed at once. */
    @Test
    fun aDistanceThatIsListedTwiceIsOnePlace() {
        val pois = listOf(15 * POI_KM, 15 * POI_KM, 32.6 * POI_KM)
        assertPoiLive(5 * POI_KM, PoiCalcs.TO_POI, riderAt(10 * POI_KM, pois))
        assertPoiLive(17.1 * POI_KM, PoiCalcs.TO_POI, riderAt(15.5 * POI_KM, pois))
    }

    /** The rider stops at a café a little past its place on the route: it is still that one. */
    @Test
    fun aPoiIsReachedUntilFiftyMetresPastIt() {
        assertEquals(50.0, PoiCalcs.PASSED_M, 0.0)
        val pois = listOf(15 * POI_KM, 32.6 * POI_KM)
        for (past in listOf(0.0, 1.0, 50.0)) {
            val at = riderAt(15 * POI_KM + past, pois)
            assertEquals("$past m", Reading.Live(0.0), toPoi(at))
            assertEquals("$past m", Reading.Live(0.0), PoiCalcs.TIME_TO_POI.compute(at))
            assertEquals("$past m", Reading.Live(17 * POI_HOUR), PoiCalcs.ETA_AT_POI.compute(at))
        }
        assertPoiLive(17_549.0, PoiCalcs.TO_POI, riderAt(15_051.0, pois))
        val atTheLast = riderAt(32.6 * POI_KM, pois)
        assertEquals(Reading.Live(0.0), toPoi(atTheLast))
        assertEquals(Reading.Live(17 * POI_HOUR), PoiCalcs.ETA_AT_POI.compute(atTheLast))
        assertEquals(Reading.Live(0.0), PoiCalcs.ASCENT_TO_POI.compute(atTheLast))
        assertEquals(Reading.Live(0.0), PoiCalcs.DESCENT_TO_POI.compute(atTheLast))
    }

    /** The numbers of [calc] at one place after the other, each time with what it said before. */
    private fun walk(calc: DerivedCalc, pois: List<Double>, places: List<Double?>): List<Reading> {
        var leftPoiM: Double? = null
        return places.map { at ->
            val here = at?.let { riderAt(it, pois) }
                ?: poiInputs(poiNav(pois = pois), poiDestination(leftM = null))
            leftPoiM = calc.leftPoiM(here.copy(leftPoiM = leftPoiM))
            calc.compute(here.copy(leftPoiM = leftPoiM))
        }
    }

    /** A place on the route shakes while the rider stands: the café is 50 m past its place. */
    @Test
    fun aPoiThatWasLeftIsNextAgainOnlyNearIt() {
        assertEquals(25.0, PoiCalcs.BACK_M, 0.0)
        val pois = listOf(15 * POI_KM, 32.6 * POI_KM)
        val past = listOf(48.0, 51.0, 49.0, 52.0, 26.0, 25.0, 49.0, 50.0, 51.0, 30.0)
        val isThere = listOf(true, false, false, false, false, true, true, true, false, false)
        // An arrival is never 0, and to the next POI here it only goes up.
        for ((name, calc) in poiCalcs - "ETA AT POI" - "DESCENT TO POI") {
            val seen = walk(calc, pois, past.map { 15 * POI_KM + it })
            assertEquals(name, isThere, seen.map { it == Reading.Live(0.0) })
        }
    }

    /** After the last one it is the number or none that would change to and fro. */
    @Test
    fun theLastPoiThatWasLeftStaysBehind() {
        val pois = listOf(15 * POI_KM, 32.6 * POI_KM)
        val seen = walk(PoiCalcs.TO_POI, pois, listOf(32_651.0, 32_649.0, 32_626.0, 32_625.0))
        assertEquals(listOf(poiNone, poiNone, poiNone, Reading.Live(0.0)), seen)
    }

    /** A gap says nothing of the place. A rider who turns round has the POI ahead again. */
    @Test
    fun whatWasLeftIsKeptThroughAGapAndForgottenBeforeThePoi() {
        val pois = listOf(15 * POI_KM, 32.6 * POI_KM)
        val seen = walk(PoiCalcs.TO_POI, pois, listOf(15_051.0, null, 15_040.0, 14_900.0, 15_040.0))
        val expected = listOf(17_549.0, null, 17_560.0, 100.0, 0.0)
        assertEquals(expected, seen.map { (it as? Reading.Live)?.value })
    }

    /** The second of two POIs is left on its own: the one before it is not next again by that. */
    @Test
    fun eachPoiIsLeftOnItsOwn() {
        val pois = listOf(15_000.0, 15_200.0, 32_600.0)
        val places = listOf(15_060.0, 15_190.0, 15_210.0, 15_251.0, 15_240.0)
        val seen = walk(PoiCalcs.TO_POI, pois, places)
        val expected = listOf(140.0, 10.0, 0.0, 17_349.0, 17_360.0)
        assertEquals(expected, seen.map { (it as? Reading.Live)?.value })
    }

    @Test
    fun pastTheLastPoiThereIsNoneAhead() {
        val pois = listOf(15 * POI_KM, 32.6 * POI_KM)
        for ((name, calc) in poiCalcs) {
            assertEquals(name, Reading.Live::class, calc.compute(riderAt(32_650.0, pois))::class)
            assertEquals(name, poiNone, calc.compute(riderAt(32_651.0, pois)))
        }
    }

    /** Two POIs on one square: the second one does not wait for the first to be left behind. */
    @Test
    fun aPoiThatIsNearTheOneBeforeItIsNextAtOnce() {
        val near = listOf(15_000.0, 15_050.0)
        assertPoiLive(49.0, PoiCalcs.TO_POI, riderAt(15_001.0, near))
        assertPoiLive(0.0, PoiCalcs.TO_POI, riderAt(15_100.0, near))
        val apart = listOf(15_000.0, 15_051.0)
        assertPoiLive(0.0, PoiCalcs.TO_POI, riderAt(15_050.0, apart))
        assertPoiLive(0.0, PoiCalcs.TO_POI, riderAt(15_051.0, apart))
    }

    /** Without this one, the open cases below could pass for the wrong reason. */
    @Test
    fun withEveryInputAllFiveHaveANumber() {
        for ((name, calc) in poiCalcs) {
            assertEquals(name, Reading.Live::class, calc.compute(poiInputs())::class)
        }
    }

    @Test
    fun withoutARouteTheReasonIsNoRoute() {
        val idle = NavKind.IDLE
        val none = poiInputs(poiNav(idle, routeM = null, pois = emptyList(), profile = emptyList()))
        for ((name, calc) in poiCalcs) {
            assertEquals(name, Reading.NoData(Why.NO_ROUTE), calc.compute(none))
            assertEquals(name, Reading.NoData(Why.NO_ROUTE), calc.compute(poiInputs(poiNav(idle))))
            val nothing = poiInputs(poiNav(idle), destination = null, speed = null, clock = null)
            assertEquals(name, Reading.NoData(Why.NO_ROUTE), calc.compute(nothing))
        }
    }

    @Test
    fun everyOpenCaseOfTheRouteGivesNoDataInAllFive() {
        val cases = mapOf(
            "a destination without a route" to poiInputs(poiNav(NavKind.DESTINATION)),
            "a reversed route" to poiInputs(poiNav(reversed = true)),
            "a route without its length" to poiInputs(poiNav(routeM = null)),
            "a route without POIs" to poiInputs(poiNav(pois = emptyList())),
            "no word on the route" to poiInputs(destination = poiDestination(onRoute = null)),
            "a word on the route that is no number" to
                poiInputs(destination = poiDestination(onRoute = Double.NaN)),
            "a point without the distance" to poiInputs(destination = poiDestination(leftM = null)),
            "a distance that is no number" to
                poiInputs(destination = poiDestination(leftM = Double.NaN)),
            "searching" to poiInputs(destination = StreamSample.Searching),
            "idle" to poiInputs(destination = StreamSample.Idle),
            "not available" to poiInputs(destination = StreamSample.NotAvailable),
            "not arrived yet" to poiInputs(destination = null),
        )
        for ((case, i) in cases) {
            for ((name, calc) in poiCalcs) {
                assertEquals("$name, $case", poiNone, calc.compute(i))
            }
        }
    }

    /**
     * Off the route, with 58 km to the route's end: the way back ends 25 km along the route, 55 km
     * before that end, so it is 3 km long. The POI at 32.6 km is 7.6 km after that place.
     */
    private fun offRoute(
        pois: List<Double> = listOf(15 * POI_KM, 32.6 * POI_KM),
        leftM: Double? = 58 * POI_KM,
        rejoinM: Double? = 25 * POI_KM,
    ) = poiInputs(
        poiNav(pois = pois, wayBack = back(rejoinM)),
        poiDestination(leftM, onRoute = 0.0),
    )

    private fun back(rejoinM: Double?) = rejoinM?.let { WayBack(3 * POI_KM, listOf(it)) }

    @Test
    fun offTheRouteTheWayBackCountsToo() {
        val off = offRoute()
        val seconds = 10_600 / 7.0 * POI_SECOND
        assertPoiLive(10.6 * POI_KM, PoiCalcs.TO_POI, off)
        assertPoiLive(seconds, PoiCalcs.TIME_TO_POI, off)
        assertPoiLive(17 * POI_HOUR + seconds, PoiCalcs.ETA_AT_POI, off)
    }

    /** As the Karoo counts to the route's end: the last metres back and the first ones on it. */
    @Test
    fun theDistanceDoesNotJumpWhenTheRiderIsBackOnTheRoute() {
        val off = poiInputs(
            poiNav(wayBack = back(25 * POI_KM)),
            poiDestination(leftM = 55_001.0, onRoute = 0.0),
        )
        assertPoiLive(7_601.0, PoiCalcs.TO_POI, off)
        val on = poiInputs(poiNav(), poiDestination(leftM = 54_999.0))
        assertPoiLive(7_599.0, PoiCalcs.TO_POI, on)
    }

    /** The Karoo's own climb left counts from there too. The way back's own climb is unknown. */
    @Test
    fun offTheRouteTheClimbCountsFromWhereTheWayBackEnds() {
        // The profile rises 200 m over its first 40 km: 5 m a km, over 7.6 km.
        assertPoiLive(38.0, PoiCalcs.ASCENT_TO_POI, offRoute())
        assertPoiLive(0.0, PoiCalcs.DESCENT_TO_POI, offRoute())
    }

    /** The rider passed the POI at 24 km and then left the route. */
    @Test
    fun aPoiBeforeTheEndOfTheWayBackIsNotAhead() {
        val passed = listOf(24 * POI_KM, 32.6 * POI_KM)
        assertPoiLive(10.6 * POI_KM, PoiCalcs.TO_POI, offRoute(passed))
        for ((name, calc) in poiCalcs) {
            assertEquals(name, poiNone, calc.compute(offRoute(listOf(24 * POI_KM))))
        }
        assertPoiLive(3 * POI_KM, PoiCalcs.TO_POI, offRoute(listOf(25 * POI_KM)))
    }

    /** The café lies off the route: the way back meets it a few metres past the café's place. */
    @Test
    fun offTheRouteAPoiJustBeforeTheEndOfTheWayBackIsTheNextOne() {
        // The way back is 3 km long.
        assertPoiLive(3 * POI_KM, PoiCalcs.TO_POI, offRoute(listOf(24_960.0, 32.6 * POI_KM)))
        assertPoiLive(10.6 * POI_KM, PoiCalcs.TO_POI, offRoute(listOf(24_949.0, 32.6 * POI_KM)))
        assertPoiLive(0.0, PoiCalcs.ASCENT_TO_POI, offRoute(listOf(24_960.0)))
    }

    /** The distance needs no such place. The climb counts as if the rider were on the route. */
    @Test
    fun offTheRouteWithoutAPlaceToRejoinTheDistanceStillCounts() {
        assertPoiLive(10.6 * POI_KM, PoiCalcs.TO_POI, offRoute(rejoinM = null))
        assertPoiLive(53.0, PoiCalcs.ASCENT_TO_POI, offRoute(rejoinM = null))
    }

    /** More way back than route before it: the rider's distance along the route is below 0. */
    @Test
    fun aWayBackThatIsLongerThanTheRouteBeforeItCounts() {
        val off = offRoute(leftM = 82 * POI_KM, rejoinM = 1 * POI_KM)
        assertPoiLive(17 * POI_KM, PoiCalcs.TO_POI, off)
        assertPoiLive(70.0, PoiCalcs.ASCENT_TO_POI, off)
    }

    /** The place belongs to an older way back: on the route, or already behind the rider. */
    @Test
    fun aPlaceToRejoinThatIsOverDoesNotCount() {
        val pois = listOf(24 * POI_KM)
        val on = poiInputs(poiNav(pois = pois, wayBack = back(25 * POI_KM)))
        assertPoiLive(4 * POI_KM, PoiCalcs.TO_POI, on)
        // The rider's distance is 22 km: a POI before it is behind, also when the place is too.
        val behind = offRoute(listOf(21.5 * POI_KM), rejoinM = 21 * POI_KM)
        assertEquals(poiNone, PoiCalcs.TO_POI.compute(behind))
    }

    /**
     * 10 km out and the same road back, with a café at the turn and a POI at 16 km. The way back
     * is 3 km long and meets that road where the route passes it at 8.95 km and at 11.05 km.
     */
    @Test
    fun onARoadThatIsRiddenTwiceTheLengthsSayWhereTheWayBackEnds() {
        val nav = poiNav(
            routeM = 20 * POI_KM,
            pois = listOf(10 * POI_KM, 16 * POI_KM),
            wayBack = WayBack(3 * POI_KM, listOf(8.95 * POI_KM, 11.05 * POI_KM)),
        )
        fun toPoi(expectedKm: Double, atFirstKm: Double, riddenKm: Double) = assertPoiLive(
            expectedKm * POI_KM,
            PoiCalcs.TO_POI,
            poiInputs(
                nav,
                poiDestination((atFirstKm - riddenKm) * POI_KM, onRoute = 0.0),
                firstLeftM = atFirstKm * POI_KM,
            ),
        )
        for (ridden in listOf(0.0, 0.8, 1.5, 2.9)) {
            // 3 km back and 8.95 km from there to the end: past the café.
            toPoi(3 + 4.95 - ridden, atFirstKm = 11.95, riddenKm = ridden)
            // 3 km back and 11.05 km from there: the café is still ahead.
            toPoi(3 + 1.05 - ridden, atFirstKm = 14.05, riddenKm = ridden)
        }
    }

    /**
     * The place where the way back ends is measured on the drawn line, so the rider can be past it
     * for a moment before the Karoo says that they are on the route. No other pass counts then.
     */
    @Test
    fun atTheEndOfTheWayBackNoOtherPassTakesItsPlace() {
        fun toPoi(expectedM: Double, routeKm: Int, endsKm: List<Double>, leftM: Double) {
            val nav = poiNav(
                routeM = routeKm * POI_KM,
                pois = listOf(10 * POI_KM, 16 * POI_KM),
                wayBack = WayBack(3 * POI_KM, endsKm.map { it * POI_KM }),
            )
            val left = poiDestination(leftM, onRoute = 0.0)
            val firstLeftM = (routeKm - endsKm.first() + 3) * POI_KM
            assertPoiLive(expectedM, PoiCalcs.TO_POI, poiInputs(nav, left, firstLeftM = firstLeftM))
        }
        for (pastM in listOf(-1.0, 1.0, 20.0)) {
            // The café at the turn of a road that is ridden out and back.
            toPoi(1_050 - pastM, 20, listOf(8.95, 11.05), leftM = 11_050 - pastM)
            // A loop: the way leads to its start, which is its end too.
            toPoi(10_000 - pastM, 80, listOf(0.0, 80.0), leftM = 80_000 - pastM)
        }
    }

    /** The app was not there when the way back began: what is left of it is no longer than it. */
    @Test
    fun aPassFurtherThanTheWayBackIsLongDoesNotCount() {
        val nav = poiNav(
            routeM = 20 * POI_KM,
            pois = listOf(10 * POI_KM, 16 * POI_KM),
            wayBack = WayBack(3 * POI_KM, listOf(8.95 * POI_KM, 11.05 * POI_KM)),
        )
        // 1.8 km back and 8.95 km from there to the end.
        val left = poiDestination(12.85 * POI_KM, onRoute = 0.0)
        assertPoiLive(2.85 * POI_KM, PoiCalcs.TO_POI, poiInputs(nav, left))
    }

    /** Breadcrumb navigation knows no way back, so it has no distance either. */
    @Test
    fun offTheRouteWithoutADistanceThereIsNoNumber() {
        for ((name, calc) in poiCalcs) {
            assertEquals(name, poiNone, calc.compute(offRoute(leftM = null, rejoinM = null)))
        }
    }

    /** A place that the rider shared from the phone in the middle of the route, 4.2 km away. */
    private fun toPoint(
        leftM: Double? = 4.2 * POI_KM,
        state: Double? = 1.0,
        onTheWay: Boolean = true,
    ) = poiInputs(
        poiNav(NavKind.DESTINATION, null, pois = emptyList(), onTheWay = onTheWay),
        poiDestination(leftM, state = state),
    )

    @Test
    fun aPointOnTheWayIsTheNextPoi() {
        assertPoiLive(4.2 * POI_KM, PoiCalcs.TO_POI, toPoint())
        assertPoiLive(600 * POI_SECOND, PoiCalcs.TIME_TO_POI, toPoint())
        assertPoiLive(17 * POI_HOUR + 600 * POI_SECOND, PoiCalcs.ETA_AT_POI, toPoint())
        // The last 4.2 km of a profile that falls 300 m over its last 40.
        assertPoiLive(31.5, PoiCalcs.DESCENT_TO_POI, toPoint())
        assertPoiLive(4.2 * POI_KM, PoiCalcs.TO_POI, toPoint(state = null))
        for ((name, calc) in poiCalcs) {
            assertEquals(name, poiNone, calc.compute(toPoint(onTheWay = false)))
        }
    }

    /**
     * For a moment after a start the Karoo still sends the distance of the navigation before it,
     * with that one's state. It is a gap: the number is about to come.
     */
    @Test
    fun aDistanceOfTheNavigationBeforeIsNotRead() {
        val stale = mapOf(
            "a route's, on the way to a point" to toPoint(state = 0.0),
            "a point's, on a route" to
                poiInputs(destination = poiDestination(state = 1.0)),
        )
        for ((case, i) in stale) for ((name, calc) in poiCalcs) {
            assertEquals("$name, $case", poiNone, calc.compute(i))
            assertTrue("$name, $case", calc.isGap(i))
        }
        assertPoiLive(
            12.6 * POI_KM, PoiCalcs.TO_POI, poiInputs(destination = poiDestination(state = 0.0)),
        )
    }

    /** The way back first, then the route: the climb gets less only on the route. */
    @Test
    fun inAGapTheMetresRiddenComeOffTheLastWay() {
        val last = offRoute()
        // The new way back is there before its distance, and it says nothing about the old way.
        val now = poiInputs(
            poiNav(wayBack = WayBack(9 * POI_KM, listOf(30 * POI_KM))),
            poiDestination(leftM = null, onRoute = 0.0),
            clock = poiPoint(ValueIds.CLOCK_TIME, 18 * POI_HOUR),
        )
        fun assertGone(expected: Double, calc: DerivedCalc, riddenM: Double) {
            assertTrue(calc.isGap(now))
            val live = calc.goOn(last, now, riddenM) as Reading.Live
            assertEquals("after $riddenM m", expected, live.value, 1e-6)
        }
        for ((riddenM, leftM, upM) in listOf(
            Triple(0.0, 10_600.0, 38.0),
            Triple(2_000.0, 8_600.0, 38.0),
            Triple(4_000.0, 6_600.0, 33.0),
            Triple(10_600.0, 0.0, 0.0),
            Triple(50_000.0, 0.0, 0.0),
        )) {
            val seconds = leftM / 7 * POI_SECOND
            assertGone(leftM, PoiCalcs.TO_POI, riddenM)
            assertGone(seconds, PoiCalcs.TIME_TO_POI, riddenM)
            assertGone(18 * POI_HOUR + seconds, PoiCalcs.ETA_AT_POI, riddenM)
            assertGone(upM, PoiCalcs.ASCENT_TO_POI, riddenM)
            assertGone(0.0, PoiCalcs.DESCENT_TO_POI, riddenM)
        }
    }

    /** Nothing to go on from, or no speed: the caller keeps what it had. */
    @Test
    fun aGapWithoutANumberBeforeItSaysNothing() {
        val gap = poiInputs(destination = poiDestination(leftM = null))
        for ((name, calc) in poiCalcs) assertNull(name, calc.goOn(gap, gap, 10.0))
        val still = poiInputs(
            destination = poiDestination(leftM = null),
            speed = poiPoint(ValueIds.AVERAGE_SPEED, 0.0),
        )
        assertNull(PoiCalcs.TIME_TO_POI.goOn(poiInputs(), still, 10.0))
    }

    /** The Karoo has no distance any more: the rider is there. */
    @Test
    fun theWayIsOverWhenTheDistanceIsNotAvailable() {
        val there = StreamSample.NotAvailable
        for ((name, calc) in poiCalcs) {
            assertTrue(name, calc.isOver(poiInputs(toPoint().nav, there)))
            assertTrue(name, calc.isOver(poiInputs(destination = there)))
            assertFalse(name, calc.isOver(poiInputs(poiNav(NavKind.IDLE), there)))
            for (other in listOf(StreamSample.Idle, StreamSample.Lost, StreamSample.Searching)) {
                assertFalse("$name $other", calc.isOver(poiInputs(destination = other)))
            }
            assertFalse(name, calc.isOver(poiInputs(speed = there, clock = there)))
        }
    }

    /** A gap is a point that lacks the distance, while a route can have one. */
    @Test
    fun aGapIsAPointWithoutTheDistance() {
        val none = poiDestination(leftM = null)
        for ((name, calc) in poiCalcs) {
            assertTrue(name, calc.isGap(poiInputs(destination = none)))
            assertTrue(name, calc.isGap(offRoute(leftM = null)))
            assertFalse(name, calc.isGap(poiInputs()))
            assertFalse(name, calc.isGap(poiInputs(destination = StreamSample.Searching)))
            assertFalse(name, calc.isGap(poiInputs(destination = null)))
            assertFalse(name, calc.isGap(poiInputs(poiNav(reversed = true), none)))
            assertFalse(name, calc.isGap(poiInputs(poiNav().copy(breadcrumb = true), none)))
            assertFalse(name, calc.isGap(poiInputs(poiNav(NavKind.DESTINATION), none)))
            assertTrue(name, calc.isGap(toPoint(leftM = null)))
        }
    }

    /** The way to a place is there before its profile: only the climb waits for that. */
    @Test
    fun aWayWithoutItsProfileIsLateForTheClimb() {
        val climb = setOf(PoiCalcs.ASCENT_TO_POI, PoiCalcs.DESCENT_TO_POI)
        val nav = toPoint().nav.copy(routeElevation = emptyList())
        for ((name, calc) in poiCalcs) {
            assertFalse(name, calc.isLate(toPoint()))
            assertEquals(name, calc in climb, calc.isLate(toPoint().copy(nav = nav)))
            assertFalse(name, calc.isGap(toPoint().copy(nav = nav)))
            assertFalse("$name in a gap", calc.isLate(toPoint(leftM = null).copy(nav = nav)))
            assertFalse(name, calc.isLate(poiInputs(poiNav(profile = emptyList()))))
        }
    }

    @Test
    fun aReadingIsNeverANumberThatIsNotFinite() {
        for (bad in listOf(Double.POSITIVE_INFINITY, Double.NaN)) {
            val i = poiInputs(poiNav(pois = listOf(bad)))
            for ((name, calc) in poiCalcs) assertEquals("$name $bad", poiNone, calc.compute(i))
        }
    }

    /** The caller opens these streams and no other. */
    @Test
    fun eachCalculationNamesTheStreamsItReads() {
        val destination = poiStream(ValueIds.DISTANCE_TO_DESTINATION)
        val speed = poiStream(ValueIds.AVERAGE_SPEED)
        val clock = poiStream(ValueIds.CLOCK_TIME)
        assertEquals(listOf(destination), PoiCalcs.TO_POI.inputs)
        assertEquals(listOf(destination, speed), PoiCalcs.TIME_TO_POI.inputs)
        assertEquals(listOf(destination, speed, clock), PoiCalcs.ETA_AT_POI.inputs)
        assertEquals(listOf(destination), PoiCalcs.ASCENT_TO_POI.inputs)
        assertEquals(listOf(destination), PoiCalcs.DESCENT_TO_POI.inputs)
    }

    /** A calculation that waits for a stream it does not name would never have a number. */
    @Test
    fun eachCalculationNeedsOnlyTheStreamsItNames() {
        val all = poiInputs()
        for ((name, calc) in poiCalcs) {
            val named = calc.inputs.map { it.typeId }
            val own = all.copy(samples = all.samples.filterKeys { it in named })
            assertEquals(name, Reading.Live::class, calc.compute(own)::class)
            assertEquals(name, calc.compute(all), calc.compute(own))
        }
    }

    /** The way to a POI is there before the ride starts and in a pause. */
    @Test
    fun theRidePhaseChangesNothing() {
        for (ride in RidePhase.entries) {
            for ((name, calc) in poiCalcs) {
                val i = poiInputs().copy(ride = ride)
                assertEquals("$name $ride", calc.compute(poiInputs()), calc.compute(i))
            }
        }
    }

    /** The SDK only says that the number is 0 or more. */
    @Test
    fun anyNumberAboveZeroIsOnTheRoute() {
        val two = poiInputs(destination = poiDestination(onRoute = 2.0))
        for ((name, calc) in poiCalcs) {
            assertEquals(name, calc.compute(poiInputs()), calc.compute(two))
        }
    }

    @Test
    fun theDistanceIsNotRounded() {
        val i = riderAt(10_000.25, listOf(9_000.0, 15_000.875))
        assertPoiLive(5_000.625, PoiCalcs.TO_POI, i)
    }

    @Test
    fun noneKeepsRideMemory() {
        val memory = RideMemory(batteryPct = 80.0, rideTimeMs = 1, wallMs = 2)
        for ((name, calc) in poiCalcs) {
            assertFalse(name, calc.keepsMemory)
            assertNull(name, calc.memory(poiInputs()))
            assertEquals(name, memory, calc.memory(poiInputs().copy(memory = memory)))
        }
    }

    /** The raw unit of each answer is the one its catalogue row is formatted from. */
    @Test
    fun eachAnswerIsFormattedByItsOwnRow() {
        val shown = mapOf(
            ValueIds.DOPPIO_TO_POI to "12.6",
            ValueIds.DOPPIO_TIME_TO_POI to "30:00",
            ValueIds.DOPPIO_ETA_AT_POI to "17:30",
            ValueIds.DOPPIO_ASCENT_TO_POI to "63",
            ValueIds.DOPPIO_DESCENT_TO_POI to "0",
        )
        val metric = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)
        for ((id, text) in shown) {
            val row = poiRow(id)
            val calc = DerivedTable.of((row.source as SourceDef.Derived).calc)
            val live = calc.compute(poiInputs()) as Reading.Live
            assertEquals(id.value, Shown.Text(text), Formatter.format(row, live, metric, true, UTC))
        }
    }
}

package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.format.Shown
import com.alex.karoo.doppio.app.core.values.NavKind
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

    @Test
    fun atThePoiItselfTheWayIsZeroAndAMetreLaterTheNextOneCounts() {
        val pois = listOf(15 * POI_KM, 32.6 * POI_KM)
        assertEquals(Reading.Live(0.0), toPoi(riderAt(15 * POI_KM, pois)))
        assertPoiLive(17_599.0, PoiCalcs.TO_POI, riderAt(15_001.0, pois))
        val atTheLast = riderAt(32.6 * POI_KM, pois)
        assertEquals(Reading.Live(0.0), toPoi(atTheLast))
        assertEquals(Reading.Live(17 * POI_HOUR), PoiCalcs.ETA_AT_POI.compute(atTheLast))
        assertEquals(Reading.Live(0.0), PoiCalcs.ASCENT_TO_POI.compute(atTheLast))
        assertEquals(Reading.Live(0.0), PoiCalcs.DESCENT_TO_POI.compute(atTheLast))
    }

    @Test
    fun pastTheLastPoiThereIsNoneAhead() {
        val past = riderAt(32_601.0, listOf(15 * POI_KM, 32.6 * POI_KM))
        for ((name, calc) in poiCalcs) assertEquals(name, poiNone, calc.compute(past))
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
            "off the route" to poiInputs(destination = poiDestination(onRoute = 0.0)),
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

    /** A POI a quarter of a metre behind is behind. */
    @Test
    fun theDistanceIsNotRounded() {
        val i = riderAt(10_000.25, listOf(10_000.0, 15_000.875))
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

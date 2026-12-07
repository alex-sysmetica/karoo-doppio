package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.format.Shown
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import java.time.ZoneOffset.UTC
import org.junit.Assert.assertEquals
import org.junit.Test

/** TIME TO POI and ETA AT POI: the way to the POI at the average speed. */
class TimeToPoiTest {
    private val timed = mapOf(
        "TIME TO POI" to PoiCalcs.TIME_TO_POI,
        "ETA AT POI" to PoiCalcs.ETA_AT_POI,
    )

    @Test
    fun theSpeedIsTheAverageSpeedOfTheRide() {
        assertEquals(ValueIds.AVERAGE_SPEED, PoiCalcs.SPEED_MODEL)
    }

    @Test
    fun theTimeIsTheDistanceOverTheSpeed() {
        assertPoiLive(1_800_000.0, PoiCalcs.TIME_TO_POI, poiInputs())
        val faster = poiInputs(speed = poiPoint(ValueIds.AVERAGE_SPEED, 10.0))
        assertPoiLive(1_260_000.0, PoiCalcs.TIME_TO_POI, faster)
    }

    @Test
    fun theEtaIsTheClockAndThatTime() {
        assertPoiLive(17.5 * POI_HOUR, PoiCalcs.ETA_AT_POI, poiInputs())
        val morning = poiInputs(clock = poiPoint(ValueIds.CLOCK_TIME, 9.25 * POI_HOUR))
        assertPoiLive(9.75 * POI_HOUR, PoiCalcs.ETA_AT_POI, morning)
    }

    /** 12.6 km at 6.4 m/s take 1,968.75 s. The clock keeps its part of a second too. */
    @Test
    fun theTimeAndTheEtaAreNotRounded() {
        val i = poiInputs(
            speed = poiPoint(ValueIds.AVERAGE_SPEED, 6.4),
            clock = poiPoint(ValueIds.CLOCK_TIME, 17 * POI_HOUR + 125.0),
        )
        assertPoiLive(1_968_750.0, PoiCalcs.TIME_TO_POI, i)
        assertPoiLive(17 * POI_HOUR + 1_968_875.0, PoiCalcs.ETA_AT_POI, i)
    }

    /**
     * The ETA is an instant, as the clock is: ten to midnight and half an hour is twenty past
     * midnight of the next day. Only its text starts again at 0.
     */
    @Test
    fun anEtaPastMidnightKeepsItsDayAndItsTextStartsAgainAtZero() {
        val tenToMidnight = 24 * POI_HOUR - 600 * POI_SECOND
        val late = poiInputs(clock = poiPoint(ValueIds.CLOCK_TIME, tenToMidnight))
        assertPoiLive(24 * POI_HOUR + 1_200 * POI_SECOND, PoiCalcs.ETA_AT_POI, late)
        assertEquals("00:20", etaText(late))
        val atMidnight = poiInputs(clock = poiPoint(ValueIds.CLOCK_TIME, 23.5 * POI_HOUR))
        assertPoiLive(24 * POI_HOUR, PoiCalcs.ETA_AT_POI, atMidnight)
        assertEquals("00:00", etaText(atMidnight))
        val nextDayButOne = poiInputs(speed = poiPoint(ValueIds.AVERAGE_SPEED, 0.1))
        assertPoiLive((17 + 35) * POI_HOUR, PoiCalcs.ETA_AT_POI, nextDayButOne)
        assertEquals("04:00", etaText(nextDayButOne))
    }

    @Test
    fun withoutASpeedAboveZeroThereIsNoTime() {
        val samples = mapOf(
            "0" to poiPoint(ValueIds.AVERAGE_SPEED, 0.0),
            "below 0" to poiPoint(ValueIds.AVERAGE_SPEED, -7.0),
            "no key" to poiPoint(ValueIds.AVERAGE_SPEED, null),
            "no number" to poiPoint(ValueIds.AVERAGE_SPEED, Double.NaN),
            "infinite" to poiPoint(ValueIds.AVERAGE_SPEED, Double.POSITIVE_INFINITY),
            "searching" to StreamSample.Searching,
            "idle" to StreamSample.Idle,
            "not available" to StreamSample.NotAvailable,
            "not arrived yet" to null,
        )
        for ((case, sample) in samples) {
            val i = poiInputs(speed = sample)
            for ((name, calc) in timed) assertEquals("$name, $case", poiNone, calc.compute(i))
            assertPoiLive(12.6 * POI_KM, PoiCalcs.TO_POI, i, case)
        }
    }

    /** At the POI too: 0 m at no speed is no time of 0. */
    @Test
    fun atThePoiTheTimeIsZeroOnlyWithASpeed() {
        val there = poiNav(pois = listOf(20 * POI_KM))
        assertEquals(Reading.Live(0.0), PoiCalcs.TIME_TO_POI.compute(poiInputs(there)))
        val still = poiInputs(there, speed = poiPoint(ValueIds.AVERAGE_SPEED, 0.0))
        assertEquals(poiNone, PoiCalcs.TIME_TO_POI.compute(still))
    }

    /** The smallest speed above 0 makes the time infinite. */
    @Test
    fun aTimeThatIsNotFiniteIsNoData() {
        val crawl = poiInputs(speed = poiPoint(ValueIds.AVERAGE_SPEED, Double.MIN_VALUE))
        for ((name, calc) in timed) assertEquals(name, poiNone, calc.compute(crawl))
    }

    @Test
    fun withoutAClockThereIsNoEtaButStillATime() {
        val samples = mapOf(
            "no key" to poiPoint(ValueIds.CLOCK_TIME, null),
            "no number" to poiPoint(ValueIds.CLOCK_TIME, Double.NaN),
            "searching" to StreamSample.Searching,
            "idle" to StreamSample.Idle,
            "not arrived yet" to null,
        )
        for ((case, sample) in samples) {
            val i = poiInputs(clock = sample)
            assertEquals(case, poiNone, PoiCalcs.ETA_AT_POI.compute(i))
            assertPoiLive(1_800_000.0, PoiCalcs.TIME_TO_POI, i, case)
        }
    }

    private fun etaText(i: DerivedInputs): String {
        val live = PoiCalcs.ETA_AT_POI.compute(i) as Reading.Live
        val metric = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)
        val row = poiRow(ValueIds.DOPPIO_ETA_AT_POI)
        return (Formatter.format(row, live, metric, clock24h = true, zone = UTC) as Shown.Text).text
    }
}

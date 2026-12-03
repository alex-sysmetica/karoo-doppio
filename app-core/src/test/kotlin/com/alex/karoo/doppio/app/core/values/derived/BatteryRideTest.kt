package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Whole rides, moment by moment, with the ride memory stored in between as the caller of the
 * calculations stores it. A row holds the minutes of the wall clock, of the total time and of the
 * recorded time, the level, and what DRAIN reads in percent per hour (`null`: no number).
 */
class BatteryRideTest {
    /** The stored record: it outlives the process. */
    private var stored: RideMemory? = null

    @Test
    fun aRideWithALongPause() {
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 82.0, drain = null),
            Moment(wall = 10, total = 10, recorded = 10, level = 82.0, drain = null),
            Moment(wall = 15, total = 15, recorded = 15, level = 81.0, drain = 4.0),
            Moment(wall = 60, total = 60, recorded = 60, level = 76.0, drain = 6.0),
            // An hour in a café costs less, and it counts.
            Moment(wall = 90, total = 90, recorded = 60, 75.0, drain = 14 / 3.0, PAUSED),
            Moment(wall = 120, total = 120, recorded = 60, 74.0, drain = 4.0, PAUSED),
            Moment(wall = 121, total = 121, recorded = 61, 74.0, drain = 480 / 121.0),
            Moment(wall = 180, total = 180, recorded = 120, 67.0, drain = 5.0),
        )
        assertEquals(RideMemory(82.0, 0, 0), stored)
    }

    /** The app was installed, or the extension switched on, an hour into the ride. */
    @Test
    fun aLateStartCountsFromWhereDoppioFirstSawTheRide() {
        ride(
            Moment(wall = 60, total = 60, recorded = 50, level = null, drain = null),
            Moment(wall = 61, total = 61, recorded = 51, level = 70.0, drain = null),
            Moment(wall = 91, total = 91, recorded = 81, level = 66.0, drain = 8.0),
        )
        assertEquals(RideMemory(70.0, 61 * MINUTE, 61 * MINUTE), stored)
    }

    @Test
    fun aRecordOfYesterdayIsTakenAgain() {
        // Yesterday's ride ended while nothing of Doppio ran, so nothing cleared the record.
        stored = RideMemory(batteryPct = 95.0, rideTimeMs = 0, wallMs = -DAY)
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 80.0, drain = null),
            Moment(wall = 30, total = 30, recorded = 30, level = 77.0, drain = 6.0),
        )
        assertEquals(RideMemory(80.0, 0, 0), stored)

        // The same with a record whose ride time is above today's.
        stored = RideMemory(batteryPct = 95.0, rideTimeMs = 2 * HOUR, wallMs = -DAY)
        ride(
            Moment(wall = 5, total = 5, recorded = 5, level = 80.0, drain = null),
            Moment(wall = 35, total = 35, recorded = 35, level = 77.0, drain = 6.0),
        )
        assertEquals(RideMemory(80.0, 5 * MINUTE, 5 * MINUTE), stored)
    }

    @Test
    fun aRestartInTheMiddleOfARideKeepsTheNumber() {
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 82.0, drain = null),
            Moment(wall = 120, total = 120, recorded = 100, level = 70.0, drain = 6.0),
        )
        val record = stored
        ride(
            // A new process: the streams have given nothing yet, then one after the other.
            Moment(wall = 124, total = null, recorded = null, level = null, drain = null),
            Moment(wall = 124, total = null, recorded = null, level = 70.0, drain = null),
            Moment(wall = 124, total = 124, recorded = 104, level = 70.0, drain = 720 / 124.0),
            Moment(wall = 130, total = 130, recorded = 110, level = 69.0, drain = 6.0),
        )
        assertEquals(record, stored)
    }

    @Test
    fun chargingStartsAgainAtTheHigherLevel() {
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 40.0, drain = null),
            Moment(wall = 60, total = 60, recorded = 60, level = 30.0, drain = 10.0),
            // Plugged in at a stop. Above the start the record moves up with the battery.
            Moment(wall = 90, total = 90, recorded = 60, level = 50.0, drain = null, PAUSED),
            Moment(wall = 100, total = 100, recorded = 60, level = 60.0, drain = null, PAUSED),
            Moment(wall = 110, total = 110, recorded = 70, level = 60.0, drain = null),
            Moment(wall = 115, total = 115, recorded = 75, level = 59.0, drain = 4.0),
            Moment(wall = 160, total = 160, recorded = 120, level = 50.0, drain = 10.0),
        )
        assertEquals(RideMemory(60.0, 100 * MINUTE, 100 * MINUTE), stored)
    }

    @Test
    fun aLevelThatDropsOutGivesNoNumberAndKeepsTheRecord() {
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 82.0, drain = null),
            Moment(wall = 60, total = 60, recorded = 60, level = 76.0, drain = 6.0),
            Moment(wall = 70, total = 70, recorded = 70, level = null, drain = null),
            Moment(wall = 80, total = 80, recorded = 80, level = 74.0, drain = 6.0),
        )
    }

    @Test
    fun theNextRideStartsAfresh() {
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 82.0, drain = null),
            Moment(wall = 60, total = 60, recorded = 60, level = 76.0, drain = 6.0),
            Moment(wall = 61, total = 60, recorded = 60, level = 76.0, drain = null, IDLE),
        )
        assertEquals(null, stored)
        ride(
            Moment(wall = 63, total = 0, recorded = 0, level = 76.0, drain = null),
            Moment(wall = 93, total = 30, recorded = 30, level = 72.0, drain = 8.0),
        )
        assertEquals(RideMemory(76.0, 0, 63 * MINUTE), stored)
    }

    private class Moment(
        val wall: Int,
        val total: Int?,
        val recorded: Int?,
        val level: Double?,
        val drain: Double?,
        val phase: RidePhase = RidePhase.RECORDING,
    )

    /** Goes through the moments. Asks for the number both before the record is stored and after. */
    private fun ride(vararg moments: Moment) {
        for (moment in moments) {
            val before = inputsAt(moment)
            assertReadings(moment, before)
            for (calc in listOf(BatteryCalcs.DRAIN, BatteryCalcs.BATTERY_LEFT)) {
                stored = calc.memory(before.copy(memory = stored))
            }
            assertReadings(moment, before.copy(memory = stored))
        }
    }

    private fun assertReadings(moment: Moment, i: DerivedInputs) {
        val drain = BatteryCalcs.DRAIN.compute(i)
        val left = BatteryCalcs.BATTERY_LEFT.compute(i)
        val at = "minute ${moment.wall}"
        if (moment.drain == null) {
            assertEquals(at, Reading.NoData(Why.NOT_YET), drain)
            assertEquals(at, Reading.NoData(Why.NOT_YET), left)
        } else {
            assertEquals(at, moment.drain, (drain as Reading.Live).value, 1e-9)
            val hoursLeft = checkNotNull(moment.level) / moment.drain
            assertEquals(at, hoursLeft * HOUR, (left as Reading.Live).value, 1e-3)
        }
    }

    private fun inputsAt(moment: Moment) = DerivedInputs(
        samples = listOfNotNull(
            sample(ValueIds.BATTERY_PERCENT, moment.level),
            sample(ValueIds.RIDE_TIME, moment.total?.let { (it * MINUTE).toDouble() }),
            // The trap: the time without pauses is there too, and must not be read.
            sample(ValueIds.ELAPSED_TIME, moment.recorded?.let { (it * MINUTE).toDouble() }),
        ).toMap(),
        nav = NavSnapshot(NavKind.IDLE, null, reversed = false, poiDistancesM = emptyList()),
        ride = moment.phase,
        memory = stored,
        nowMs = moment.wall * MINUTE,
    )

    private fun sample(id: ValueId, raw: Double?): Pair<String, StreamSample>? = raw?.let {
        val stream = ValueTableGen.rows.first { it.id == id }.source as SourceDef.Stream
        stream.typeId to StreamSample.Streaming(mapOf(stream.fieldId to raw))
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val DAY = 24 * HOUR
        val PAUSED = RidePhase.PAUSED
        val IDLE = RidePhase.IDLE
    }
}

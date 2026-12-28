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
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Whole rides, moment by moment, with the ride memory stored in between as the caller of the
 * calculations stores it. A row holds the minutes of the wall clock, of the total time and of the
 * recorded time, the level, and what DRAIN reads in percent per hour (`null`: no number). The
 * device started at minute 0 of [boot], and it is up for `up` minutes: as long as the wall clock
 * runs, unless a row says another time.
 */
class BatteryRideTest {
    /** The stored record: it outlives the process. */
    private var stored: RideMemory? = null

    /** The start of the device the rows are in. */
    private var boot = 1L

    @Test
    fun aRideWithALongPause() {
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 82.0, drain = null),
            Moment(wall = 10, total = 10, recorded = 10, level = 82.0, drain = null),
            // The first step says little: 5 % in 45 minutes since then, 6 % in the hour.
            Moment(wall = 15, total = 15, recorded = 15, level = 81.0, drain = null),
            Moment(wall = 60, total = 60, recorded = 60, level = 76.0, drain = 6.0),
            // An hour in a café costs less, and it counts.
            Moment(wall = 90, total = 90, recorded = 60, 75.0, drain = 14 / 3.0, PAUSED),
            Moment(wall = 120, total = 120, recorded = 60, 74.0, drain = 4.0, PAUSED),
            Moment(wall = 121, total = 121, recorded = 61, 74.0, drain = 4.0),
            Moment(wall = 180, total = 180, recorded = 120, 67.0, drain = 5.0),
        )
        val counted = memory(82.0, total = 0, wall = 0).firstStep(81.0, total = 15)
        assertEquals(counted.stepped(67.0, total = 180), stored)
    }

    /** The app was installed, or the extension switched on, an hour into the ride. */
    @Test
    fun aLateStartCountsFromWhereDoppioFirstSawTheRide() {
        ride(
            Moment(wall = 60, total = 60, recorded = 50, level = null, drain = null),
            Moment(wall = 61, total = 61, recorded = 51, level = 70.0, drain = null),
            Moment(wall = 91, total = 91, recorded = 81, level = 66.0, drain = 8.0),
        )
        assertEquals(memory(70.0, total = 61, wall = 61).stepped(66.0, total = 91), stored)
    }

    @Test
    fun aRecordOfYesterdayIsTakenAgain() {
        // Yesterday's ride ended while nothing of Doppio ran, so nothing cleared the record.
        stored = RideMemory(batteryPct = 95.0, rideTimeMs = 0, wallMs = -DAY)
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 80.0, drain = null),
            Moment(wall = 30, total = 30, recorded = 30, level = 77.0, drain = 6.0),
        )
        assertEquals(memory(80.0, total = 0, wall = 0).stepped(77.0, total = 30), stored)

        // The same with a record whose ride time is above today's.
        stored = RideMemory(batteryPct = 95.0, rideTimeMs = 2 * HOUR, wallMs = -DAY)
        ride(
            Moment(wall = 5, total = 5, recorded = 5, level = 80.0, drain = null),
            Moment(wall = 35, total = 35, recorded = 35, level = 77.0, drain = 6.0),
        )
        assertEquals(memory(80.0, total = 5, wall = 5).stepped(77.0, total = 35), stored)
    }

    /**
     * The battery ran empty in the last ride, so nothing cleared its record of 60 %. It is charged
     * to 55 % only, and the clock is a day behind until the first GPS fix. That fix does not start
     * the new ride's numbers again either.
     */
    @Test
    fun anEmptyKarooWithAClockBehindDoesNotCountFromTheRideBefore() {
        stored = memory(60.0, total = 0, wall = 0)
        boot = 2
        val behind = -24 * 60
        ride(
            Moment(wall = behind, total = 0, recorded = 0, level = 55.0, drain = null, up = 1),
            Moment(wall = behind + 3, total = 3, recorded = 3, level = 54.0, drain = null, up = 4),
            Moment(wall = 600, total = 10, recorded = 10, level = 54.0, drain = null, up = 11),
            Moment(wall = 613, total = 23, recorded = 23, level = 52.0, drain = 6.0, up = 24),
        )
        val counted = memory(55.0, total = 0, wall = behind, up = 1).firstStep(54.0, total = 3)
        assertEquals(counted.stepped(52.0, total = 23), stored)
    }

    /** The first GPS fix sets the clock three hours ahead, 20 minutes into the ride. */
    @Test
    fun aClockSetDuringTheRideDoesNotStartTheNumbersAgain() {
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 82.0, drain = null),
            Moment(wall = 20, total = 20, recorded = 20, level = 80.0, drain = 6.0),
            Moment(wall = 210, total = 30, recorded = 30, level = 79.0, drain = 6.0, up = 30),
            // And back by a day.
            Moment(wall = -1_400, total = 40, recorded = 40, level = 78.0, drain = 6.0, up = 40),
        )
        assertEquals(memory(82.0, total = 0, wall = 0).stepped(78.0, total = 40), stored)
    }

    /** The Karoo is switched off and on in the ride. Its clock is right, so the record holds. */
    @Test
    fun aRestartOfTheKarooInTheMiddleOfARideKeepsTheNumber() {
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 82.0, drain = null, up = 500),
            Moment(wall = 60, total = 60, recorded = 60, level = 76.0, drain = 6.0, up = 560),
        )
        val record = stored
        boot = 2
        ride(Moment(wall = 90, total = 90, recorded = 88, level = 73.0, drain = 6.0, up = 1))
        assertEquals(record?.stepped(73.0, total = 90), stored)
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
            Moment(wall = 124, total = 124, recorded = 104, level = 70.0, drain = 6.0),
            Moment(wall = 130, total = 130, recorded = 110, level = 69.0, drain = 6.0),
        )
        assertEquals(record?.stepped(69.0, total = 130), stored)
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
            Moment(wall = 115, total = 115, recorded = 75, level = 59.0, drain = null),
            Moment(wall = 160, total = 160, recorded = 120, level = 50.0, drain = 10.0),
        )
        val counted = memory(60.0, total = 100, wall = 100).firstStep(59.0, total = 115)
        assertEquals(counted.stepped(50.0, total = 160), stored)
    }

    /** From 84 % to 97 %, a percent a minute, in a ride that began at 100 %. */
    @Test
    fun aChargeAtAStopThatDoesNotFillTheBatteryStartsTheCountAgain() {
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 100.0, drain = null),
            Moment(wall = 10, total = 10, recorded = 10, level = 99.0, drain = null),
            Moment(wall = 160, total = 160, recorded = 160, level = 84.0, drain = 6.0),
        )
        for (minute in 1..13) ride(
            Moment(160 + minute, 160 + minute, 160, 84.0 + minute, if (minute < 2) 6.0 else null),
        )
        ride(
            Moment(wall = 180, total = 180, recorded = 167, level = 96.0, drain = null),
            Moment(wall = 190, total = 190, recorded = 177, level = 95.0, drain = 6.0),
            Moment(wall = 200, total = 200, recorded = 187, level = 94.0, drain = 6.0),
        )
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
        assertEquals(memory(76.0, total = 0, wall = 63).stepped(72.0, total = 30), stored)
    }

    /**
     * 6 % per hour, and two hours on a power bank that has filled the battery. Of these half an
     * hour counts at most, less and less with each step.
     */
    @Test
    fun theTimeOnAPowerBankDoesNotCount() {
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 86.0, drain = null),
            Moment(wall = 10, total = 10, recorded = 10, level = 85.0, drain = null),
            Moment(wall = 20, total = 20, recorded = 20, level = 84.0, drain = 6.0),
        )
        for (minute in 1..16) ride(
            Moment(20 + minute, 20 + minute, 20, 84.0 + minute, if (minute < 2) 6.0 else null),
        )
        ride(
            Moment(wall = 150, total = 150, recorded = 20, level = 100.0, drain = null),
            Moment(wall = 160, total = 160, recorded = 30, level = 99.0, drain = null),
            Moment(wall = 170, total = 170, recorded = 40, level = 98.0, drain = 3.0),
            Moment(wall = 230, total = 230, recorded = 100, level = 92.0, drain = 4.8),
            Moment(wall = 370, total = 370, recorded = 240, level = 78.0, drain = 5.5),
        )
    }

    /**
     * Plugged in at 99 %: the one percent up to a full battery is a charge too. The ten minutes
     * before it do not count, and of the two hours on the charger half an hour.
     */
    @Test
    fun aChargeOfTheLastPercentStartsTheCountAgain() {
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 100.0, drain = null),
            Moment(wall = 10, total = 10, recorded = 10, level = 99.0, drain = null),
            Moment(wall = 12, total = 12, recorded = 12, level = 100.0, drain = null),
            Moment(wall = 132, total = 132, recorded = 12, level = 100.0, drain = null),
            Moment(wall = 142, total = 142, recorded = 22, level = 99.0, drain = null),
            Moment(wall = 152, total = 152, recorded = 32, level = 98.0, drain = 3.0),
        )
    }

    /** A percent up can be the battery at rest: the number stays, also after a slow start. */
    @Test
    fun aRiseOfOnePercentKeepsTheNumberAfterASlowStart() {
        ride(
            Moment(wall = 0, total = 0, recorded = 0, level = 100.0, drain = null),
            Moment(wall = 25, total = 25, recorded = 25, level = 99.0, drain = null),
            Moment(wall = 40, total = 40, recorded = 40, level = 98.0, drain = 3.0),
            Moment(wall = 45, total = 45, recorded = 45, level = 99.0, drain = 3.0),
            Moment(wall = 46, total = 46, recorded = 46, level = 98.0, drain = 3.0),
        )
    }

    /** 89 % at about 7 % per hour, and at half of that: a Karoo that saves its battery. */
    @Test
    fun theTimeLeftHasNoTeeth() {
        for (slower in listOf(1.0, 1.45, 2.0)) {
            stored = null
            assertEquals("$slower", 12.0 * slower, hoursLeftAfterARide(slower), slower / 2)
        }
    }

    /**
     * A ride second by second, with the battery's steps at the seconds a Karoo 3 made them, the
     * second one after 4 minutes, or [slower] times as long. Between two steps the time left only
     * runs down, a second in a second at most. At a step it moves by less than [slower] hours, also
     * at the first ones.
     */
    private fun hoursLeftAfterARide(slower: Double): Double {
        val steps = listOf(
            841, 1_092, 1_593, 2_093, 2_469, 2_907, 3_408, 3_972, 4_535, 4_973, 5_474,
        ).map { (it * slower).toInt() }
        var before: Double? = null
        for (second in 0..(5_800 * slower).toInt()) {
            val level = 100.0 - steps.count { it <= second }
            val moment = inputsAt(second * 1_000L, level)
            stored = BatteryCalcs.BATTERY_LEFT.memory(moment)
            val left = (BatteryCalcs.BATTERY_LEFT.compute(moment) as? Reading.Live)?.value
            val was = before
            if (left != null && was != null) {
                val step = slower * HOUR
                val most = if (second in steps) -step..step else -1_000.5..0.5
                assertTrue("${left - was} ms at second $second", left - was in most)
            }
            before = left
        }
        return before!! / HOUR
    }

    private class Moment(
        val wall: Int,
        val total: Int?,
        val recorded: Int?,
        val level: Double?,
        val drain: Double?,
        val phase: RidePhase = RidePhase.RECORDING,
        val up: Int = wall,
    )

    /** The record taken at these minutes of the ride, the wall clock and the device's start. */
    private fun memory(level: Double, total: Int, wall: Int, up: Int = wall) =
        RideMemory(level, total * MINUTE, wall * MINUTE, boot, up * MINUTE)

    private fun RideMemory.firstStep(level: Double, total: Int) =
        copy(firstPct = level, firstRideMs = total * MINUTE).stepped(level, total)

    private fun RideMemory.stepped(level: Double, total: Int) =
        copy(stepPct = level, stepRideMs = total * MINUTE)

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
            // The level changed at this minute, or it last changed at an earlier one.
            val step = i.memory?.takeIf { (it.stepPct ?: 101.0) <= checkNotNull(moment.level) }
            val nowMs = checkNotNull(moment.total) * MINUTE
            val hoursSince = (nowMs - (step?.stepRideMs ?: nowMs)) / HOUR.toDouble()
            val hoursLeft = (step?.stepPct ?: moment.level!!) / moment.drain - hoursSince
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
        sinceBoot = BootTime(boot, moment.up * MINUTE),
    )

    /** A recording ride at [rideMs], every clock with it. */
    private fun inputsAt(rideMs: Long, level: Double) = DerivedInputs(
        samples = listOfNotNull(
            sample(ValueIds.BATTERY_PERCENT, level),
            sample(ValueIds.RIDE_TIME, rideMs.toDouble()),
        ).toMap(),
        nav = NavSnapshot(NavKind.IDLE, null, reversed = false, poiDistancesM = emptyList()),
        ride = RidePhase.RECORDING,
        memory = stored,
        nowMs = rideMs,
        sinceBoot = BootTime(boot, rideMs),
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

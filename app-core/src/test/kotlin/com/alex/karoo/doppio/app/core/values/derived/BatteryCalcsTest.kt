package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.format.Shown
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.Why
import java.time.ZoneOffset.UTC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One moment of a ride at a time: the maths of DRAIN and BATTERY LEFT, and each rule of the ride
 * memory alone.
 */
class BatteryCalcsTest {
    private val calcs = listOf(BatteryCalcs.DRAIN, BatteryCalcs.BATTERY_LEFT)

    /** The memory of a ride that Doppio saw from its first second, at 82 %. */
    private val start = memory(batteryPct = 82.0, rideTimeMs = 0)

    @Test
    fun bothReadTheLevelAndTheTimeWithPausesAndKeepMemory() {
        for (calc in calcs) {
            assertEquals(listOf(LEVEL, TOTAL_TIME), calc.inputs)
            assertTrue(calc.keepsMemory)
        }
    }

    @Test
    fun theDefaults() {
        assertEquals(1.0, BatteryCalcs.MIN_LOSS_PCT, 0.0)
        assertEquals(300_000L, BatteryCalcs.MEMORY_SLACK_MS)
    }

    @Test
    fun theLossIsPerHourAndPositive() {
        assertNumber(6.0, BatteryCalcs.DRAIN, at(76.0, HOUR, start))
        assertNumber(12.0, BatteryCalcs.DRAIN, at(76.0, HOUR / 2, start))
        // 10 % in 3 hours: not rounded.
        assertNumber(3.333333333, BatteryCalcs.DRAIN, at(72.0, 3 * HOUR, start))
    }

    /** 76 % at 6 % per hour are 12 hours and 40 minutes. */
    @Test
    fun theTimeLeftIsTheLevelOverTheLoss() {
        val left = 12.0 * HOUR + 40 * MINUTE
        assertNumber(left, BatteryCalcs.BATTERY_LEFT, at(76.0, HOUR, start))
        assertNumber(0.0, BatteryCalcs.BATTERY_LEFT, at(0.0, HOUR, start))
    }

    /** What the rider reads: the answers are in the raw units of the two values. */
    @Test
    fun theTwoNumbersOnTheField() {
        val i = at(76.0, HOUR, start)
        assertEquals("-6%/h", shown(ValueIds.DOPPIO_DRAIN, BatteryCalcs.DRAIN, i))
        assertEquals("12:40", shown(ValueIds.DOPPIO_BATTERY_LEFT, BatteryCalcs.BATTERY_LEFT, i))
    }

    /** Only the part of the ride after the memory counts. */
    @Test
    fun theHoursAreThoseSinceTheMemory() {
        val late = memory(80.0, rideTimeMs = 2 * HOUR)
        assertNumber(8.0, BatteryCalcs.DRAIN, at(76.0, 2 * HOUR + HOUR / 2, late))
    }

    @Test
    fun thereIsNoNumberBeforeOnePercentIsLost() {
        for (level in listOf(82.0, 81.5, 81.01)) assertNoNumber(at(level, HOUR, start))
        assertNumber(1.0, BatteryCalcs.DRAIN, at(81.0, HOUR, start))
        assertNumber(81.0 * HOUR, BatteryCalcs.BATTERY_LEFT, at(81.0, HOUR, start))
    }

    /** A loss with no time to divide it by would be endless. */
    @Test
    fun thereIsNoNumberWhileTheRidesTimeHasNotMoved() {
        assertNoNumber(at(80.0, 0, start))
        assertNumber(2.0 * HOUR, BatteryCalcs.DRAIN, at(80.0, 1, start))
    }

    @Test
    fun aStreamWithoutANumberGivesNoNumberAndLeavesTheMemory() {
        val moment = at(76.0, HOUR, start)
        for (input in listOf(LEVEL, TOTAL_TIME)) {
            for (sample in noNumbers(input)) {
                val samples = moment.samples - input.typeId +
                    listOfNotNull(sample?.let { input.typeId to it })
                assertNoNumber(moment.copy(samples = samples))
                assertMemory(start, moment.copy(samples = samples))
                assertMemory(null, moment.copy(samples = samples, memory = null))
            }
        }
        assertNoNumber(moment.copy(samples = emptyMap()))
        assertMemory(start, moment.copy(samples = emptyMap()))
    }

    @Test
    fun theMemoryIsTakenWhileTheRideRecords() {
        val moment = at(82.0, 10 * MINUTE, memory = null)
        assertMemory(taken(moment, 82.0, 10 * MINUTE), moment)
        assertMemory(null, moment.copy(ride = RidePhase.PAUSED))
        assertNoNumber(moment.copy(ride = RidePhase.PAUSED))
    }

    @Test
    fun anIdleRideHasNoMemoryAndNoNumber() {
        val moment = at(76.0, HOUR, start).copy(ride = RidePhase.IDLE)
        assertMemory(null, moment)
        assertNoNumber(moment)
        assertMemory(null, moment.copy(memory = null))
        assertMemory(null, moment.copy(samples = emptyMap()))
    }

    @Test
    fun aPausedRideKeepsItsMemoryAndItsNumbers() {
        val moment = at(76.0, HOUR, start).copy(ride = RidePhase.PAUSED)
        assertMemory(start, moment)
        assertNumber(6.0, BatteryCalcs.DRAIN, moment)
    }

    /** The ride's time never runs back within one ride. */
    @Test
    fun aMemoryWithALaterRideTimeIsVoid() {
        val other = memory(90.0, rideTimeMs = HOUR)
        val before = at(82.0, HOUR - 1, other).copy(nowMs = WALL + MINUTE)
        assertMemory(taken(before, 82.0, HOUR - 1), before)
        assertNoNumber(before)
        val same = at(82.0, HOUR, other).copy(nowMs = WALL + MINUTE)
        assertMemory(other, same)
    }

    @Test
    fun aMemoryIsVoidWhenTheDeviceWasUpFiveMinutesLonger() {
        val moment = at(76.0, HOUR, start)
        val atTheLimit = moment.copy(sinceBoot = BootTime(BOOT, UP + HOUR + 5 * MINUTE))
        assertMemory(start, atTheLimit)
        assertNumber(6.0, BatteryCalcs.DRAIN, atTheLimit)
        val over = moment.copy(sinceBoot = BootTime(BOOT, UP + HOUR + 5 * MINUTE + 1))
        assertMemory(taken(over, 76.0, HOUR), over)
        assertNoNumber(over)
    }

    /** A clock that is set during the ride, forward or back, says nothing about the ride. */
    @Test
    fun aWallClockThatWasSetLeavesTheMemory() {
        for (jump in listOf(-24 * HOUR, 24 * HOUR)) {
            val moment = at(76.0, HOUR, start).copy(nowMs = WALL + jump)
            assertMemory(start, moment)
            assertNumber(6.0, BatteryCalcs.DRAIN, moment)
        }
    }

    /**
     * After a restart of the device, and where its starts are not known, only the wall clock can
     * tell the rides apart. Five minutes to either side it says "another ride".
     */
    @Test
    fun overARestartOfTheDeviceTheWallClockDecides() {
        val slack = 5 * MINUTE
        val unknown = start.copy(boot = null, upMs = null)
        val cases = listOf(start to BootTime(BOOT + 1, 0), start to null) +
            listOf(BootTime(BOOT, UP + HOUR), null).map { unknown to it }
        for ((memory, up) in cases) for (off in listOf(-slack - 1, -slack, slack, slack + 1)) {
            val moment = at(76.0, HOUR, memory).copy(nowMs = WALL + HOUR + off, sinceBoot = up)
            val kept = off in -slack..slack
            assertMemory(if (kept) memory else taken(moment, 76.0, HOUR), moment)
            if (kept) assertNumber(6.0, BatteryCalcs.DRAIN, moment) else assertNoNumber(moment)
        }
    }

    @Test
    fun aVoidMemoryIsDroppedWhenItCannotBeTakenAgain() {
        val void = at(76.0, HOUR, start).copy(sinceBoot = BootTime(BOOT, UP + 24 * HOUR))
        assertMemory(null, void.copy(ride = RidePhase.PAUSED))
        assertNoNumber(void.copy(ride = RidePhase.PAUSED))
        val noLevel = void.copy(samples = void.samples - LEVEL.typeId)
        assertMemory(null, noLevel)
        assertNoNumber(noLevel)
    }

    @Test
    fun aBatteryAboveTheMemoryTakesItAgain() {
        for (phase in listOf(RidePhase.RECORDING, RidePhase.PAUSED)) {
            val charged = at(83.0, HOUR, start).copy(ride = phase)
            assertMemory(taken(charged, 83.0, HOUR), charged)
            assertNoNumber(charged)
        }
        assertMemory(start, at(82.0, HOUR, start))
        assertMemory(start, at(81.0, HOUR, start))
    }

    /** One record serves both values, whichever is asked first and however often. */
    @Test
    fun theMemoryAndTheNumberOfTheSameInputsAgree() {
        val memories =
            listOf(null, start, memory(79.0, 2 * HOUR), RideMemory(50.0, 0, 0))
        for (memory in memories) for (phase in RidePhase.entries) for (level in LEVELS) {
            val moment = at(level, HOUR, memory).copy(ride = phase)
            val next = BatteryCalcs.DRAIN.memory(moment)
            assertEquals("$moment", next, BatteryCalcs.BATTERY_LEFT.memory(moment))
            val stored = moment.copy(memory = next)
            for (calc in calcs) {
                assertEquals("$moment", next, calc.memory(stored))
                assertEquals("$moment", calc.compute(moment), calc.compute(stored))
            }
        }
    }

    private fun assertNumber(expected: Double, calc: DerivedCalc, i: DerivedInputs) {
        val reading = calc.compute(i)
        assertTrue("$reading of $i", reading is Reading.Live)
        assertEquals("$i", expected, (reading as Reading.Live).value, 1e-6)
        assertNull("$i", reading.extra)
    }

    private fun assertNoNumber(i: DerivedInputs) {
        for (calc in calcs) assertEquals("$i", Reading.NoData(Why.NOT_YET), calc.compute(i))
    }

    private fun assertMemory(expected: RideMemory?, i: DerivedInputs) {
        for (calc in calcs) assertEquals("$i", expected, calc.memory(i))
    }

    private fun shown(id: ValueId, calc: DerivedCalc, i: DerivedInputs): String {
        val row = ValueTableGen.rows.first { it.id == id }
        val units = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)
        val live = calc.compute(i) as Reading.Live
        val shown = Formatter.format(row, live, units, clock24h = true, zone = UTC)
        return (shown as Shown.Text).text
    }

    /** Every way [input] gives no number. `null`: nothing arrived yet. */
    private fun noNumbers(input: SourceDef.Stream): List<StreamSample?> = listOf(
        null,
        StreamSample.Searching,
        StreamSample.Idle,
        StreamSample.NotAvailable,
        StreamSample.Streaming(emptyMap()),
        StreamSample.Streaming(mapOf("another" to 50.0)),
        StreamSample.Streaming(mapOf(input.fieldId to Double.NaN)),
        StreamSample.Streaming(mapOf(input.fieldId to Double.POSITIVE_INFINITY)),
    )

    /** The memory taken when the clocks were at [WALL] and [UP]. */
    private fun memory(batteryPct: Double, rideTimeMs: Long) =
        RideMemory(batteryPct, rideTimeMs, WALL, BOOT, UP)

    /** The memory that is taken at the moment [i]. */
    private fun taken(i: DerivedInputs, batteryPct: Double, rideTimeMs: Long) =
        RideMemory(batteryPct, rideTimeMs, i.nowMs, i.sinceBoot?.boot, i.sinceBoot?.upMs)

    /** A recording ride at [rideMs] of its total time, both clocks as far from [WALL] and [UP]. */
    private fun at(levelPct: Double, rideMs: Long, memory: RideMemory?) = DerivedInputs(
        samples = mapOf(
            LEVEL.typeId to StreamSample.Streaming(mapOf(LEVEL.fieldId to levelPct)),
            TOTAL_TIME.typeId to
                StreamSample.Streaming(mapOf(TOTAL_TIME.fieldId to rideMs.toDouble())),
        ),
        nav = NavSnapshot(NavKind.IDLE, null, reversed = false, poiDistancesM = emptyList()),
        ride = RidePhase.RECORDING,
        memory = memory,
        nowMs = WALL + rideMs - (memory?.rideTimeMs ?: 0),
        sinceBoot = BootTime(BOOT, UP + rideMs - (memory?.rideTimeMs ?: 0)),
    )

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE

        /** The wall clock when the memory was taken. */
        const val WALL = 1_790_000_000_000L

        /** The device's start then, and how long it was up. */
        const val BOOT = 7L
        const val UP = 3 * HOUR

        val LEVELS = listOf(0.0, 49.0, 50.0, 51.0, 76.0, 78.0, 79.0, 81.0, 82.0, 83.0, 100.0)

        val LEVEL = streamOf(ValueIds.BATTERY_PERCENT)
        val TOTAL_TIME = streamOf(ValueIds.RIDE_TIME)

        fun streamOf(id: ValueId): SourceDef.Stream =
            ValueTableGen.rows.first { it.id == id }.source as SourceDef.Stream
    }
}

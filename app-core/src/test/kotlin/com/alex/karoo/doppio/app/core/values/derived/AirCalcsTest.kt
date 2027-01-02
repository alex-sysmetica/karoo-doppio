package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.exp
import kotlin.math.roundToInt

/** The lowest, highest and average air temperature (KE-240). Every ride here is made up. */
class AirCalcsTest {
    /** One ride, second by second: what the three values remember, and the clocks. */
    private class Ride(var memory: AirMemory? = null) {
        var metres = 0.0
        var knowsDistance = true
        var timeMs = 0L
        var wallMs = 1_000_000_000L
        var since: BootTime? = null
        var phase = RidePhase.RECORDING

        fun inputs(air: Double?) = DerivedInputs(
            samples = buildMap {
                put(TIME.typeId, point(TIME, timeMs.toDouble()))
                if (knowsDistance) put(DISTANCE.typeId, point(DISTANCE, metres))
                put(AIR.typeId, air?.let { point(AIR, it) } ?: StreamSample.Searching)
            },
            nav = NavSnapshot(NavKind.IDLE, null, false, emptyList()),
            ride = phase,
            memory = null,
            nowMs = wallMs,
            sinceBoot = since,
            air = memory,
        )

        fun see(air: Double?) {
            memory = AirCalcs.LOWEST.air(inputs(air))
        }

        /** [seconds] of riding, [air] asked each second with the seconds since this call. */
        fun ride(seconds: Int, mps: Double = 7.0, air: (Int) -> Double) = repeat(seconds) { s ->
            pass(1)
            metres += mps
            see(air(s + 1))
        }

        /** [seconds] at a stop that nobody paused. [creep]: how far the GPS wanders, in m/s. */
        fun stand(seconds: Int, creep: Double = 0.0, air: (Int) -> Double) =
            ride(seconds, creep, air)

        fun pass(seconds: Int) {
            timeMs += seconds * 1_000L
            wallMs += seconds * 1_000L
            since = since?.let { it.copy(upMs = it.upMs + seconds * 1_000L) }
        }

        /** The lowest, the highest and the average of a field that trims its peaks. */
        fun lowest() = number(AirCalcs.LOWEST.trimmed!!)
        fun highest() = number(AirCalcs.HIGHEST.trimmed!!)
        fun average() = number(AirCalcs.AVERAGE.trimmed!!)
        fun trimmed() = Triple(lowest(), highest(), average())

        /** The same three of a field that does not. */
        fun all() =
            Triple(number(AirCalcs.LOWEST), number(AirCalcs.HIGHEST), number(AirCalcs.AVERAGE))

        private fun number(calc: DerivedCalc): Double? =
            when (val reading = calc.compute(inputs(memory?.high))) {
                is Reading.Live -> reading.value
                else -> null.also { assertEquals(Reading.NoData(Why.NOT_YET), reading) }
            }
    }

    // ---- without the trim: everything that is recorded ----

    @Test
    fun withoutTheTrimEverySecondOfTheRecordingCounts() {
        val ride = Ride()
        ride.stand(301) { 21.0 }
        assertEquals("from the start", Triple(21.0, 21.0, 21.0), ride.all())
        ride.ride(300) { 3.0 }
        val (lowest, highest, average) = ride.all()
        assertEquals(3.0, lowest!!, 0.0)
        assertEquals("a stop counts too", 21.0, highest!!, 0.0)
        assertEquals(12.0, average!!, 0.2)
        assertEquals("and the trim waits", Triple(null, null, null), ride.trimmed())
    }

    @Test
    fun aPauseDoesNotCountEitherWay() {
        val ride = Ride()
        ride.ride(1_200) { 5.0 }
        val before = ride.all() to ride.trimmed()
        ride.phase = RidePhase.PAUSED
        ride.stand(1_200) { 20.0 }
        assertEquals(before, ride.all() to ride.trimmed())
        ride.phase = RidePhase.RECORDING
        ride.ride(3_600) { cooling(20.0, 5.0, it) }
        assertEquals("the Karoo got warm all the same", 5.0, ride.lowest()!!, 0.0)
        assertTrue("${ride.highest()}", ride.highest()!! <= 9.0)
    }

    // ---- the trim: the way out of a warm room ----

    @Test
    fun theFirstNumberComesAfterFiveMinutesOfRiding() {
        val ride = Ride()
        ride.ride(STILL_S) { 12.0 }
        assertNull(ride.lowest())
        ride.ride(2 * STEP_S) { 12.0 }
        assertEquals(12.0, ride.lowest()!!, 0.0)
        assertEquals(12.0, ride.highest()!!, 0.0)
        assertEquals(12.0, ride.average()!!, 1e-9)
    }

    /**
     * Out of a room of 22° into 3°, as a case cools, in whole degrees. Five minutes within five
     * degrees are not quite the end of it: the first number that counts can be four degrees off.
     */
    @Test
    fun theWayFromAWarmRoomDoesNotCount() {
        val ride = Ride()
        ride.ride(3_600) { cooling(22.0, 3.0, it) }
        assertEquals(3.0, ride.lowest()!!, 0.0)
        assertTrue("${ride.highest()}", ride.highest()!! <= 7.0)
        assertEquals(3.0, ride.average()!!, 0.4)
    }

    /** A recording that was started on the sofa: the room stands still, but nobody rides. */
    @Test
    fun aRecordingStartedAtHomeWaitsForTheRide() {
        val ride = Ride()
        ride.stand(1_800, creep = 0.3) { 21.0 }
        assertNull(ride.highest())
        ride.ride(3_600) { cooling(21.0, 2.0, it) }
        assertTrue("${ride.highest()}", ride.highest()!! <= 6.0)
    }

    /** From a cool room into the heat it is the lowest that would be wrong. */
    @Test
    fun theWayFromACoolRoomDoesNotCountEither() {
        val ride = Ride()
        ride.ride(3_600) { cooling(20.0, 34.0, it) }
        assertTrue("${ride.lowest()}", ride.lowest()!! >= 30.0)
        assertEquals(34.0, ride.highest()!!, 0.0)
    }

    // ---- the trim: a warm café without a pause ----

    /** [minutes] in a room of 21° on a ride in 3°, and an hour more of riding. */
    private fun cafe(minutes: Int, creep: Double, jumpEveryS: Int? = null): Ride = Ride().apply {
        ride(1_800) { 3.0 }
        var inside = 3.0
        stand(minutes * 60, creep) { s ->
            if (jumpEveryS != null && s % jumpEveryS == 0) metres += 10
            cooling(3.0, 21.0, s).also { inside = it }
        }
        ride(3_600) { cooling(inside, 3.0, it) }
    }

    @Test
    fun aWarmCafeStaysOutWithAndWithoutAGpsThatWanders() {
        for (creep in listOf(0.0, 0.3, 1.0)) {
            for (minutes in listOf(6, 10, 45)) {
                val ride = cafe(minutes, creep)
                val case = "$minutes min, $creep m/s: ${ride.trimmed()}"
                assertEquals(case, 3.0, ride.lowest()!!, 0.0)
                assertTrue(case, ride.highest()!! <= 7.0)
                assertEquals(case, 3.0, ride.average()!!, 0.4)
                assertTrue("$case ${ride.all()}", ride.all().second!! > ride.highest()!!)
            }
        }
    }

    /** A fix that jumps is no riding: neither does it end the stop, nor does its number count. */
    @Test
    fun aGpsThatJumpsInTheCafeEndsNoStop() {
        for (every in listOf(20, 60, 100, 115)) {
            val ride = cafe(minutes = 20, creep = 0.0, jumpEveryS = every)
            assertTrue("$every s: ${ride.trimmed()}", ride.highest()!! <= 7.0)
        }
    }

    /** A ride that is stopped at home an hour late. */
    @Test
    fun aRecordingLeftOnAtHomeChangesNothing() {
        val ride = Ride()
        ride.ride(1_800) { 3.0 }
        val before = ride.trimmed()
        ride.stand(3_600, creep = 0.3) { cooling(3.0, 21.0, it) }
        assertEquals(before, ride.trimmed())
        assertEquals(21.0, ride.all().second!!, 0.0)
    }

    @Test
    fun aLongStopStartsTheWaitAgainAndKeepsWhatWasCounted() {
        val ride = Ride()
        ride.ride(1_200) { 5.0 }
        val before = ride.trimmed()
        ride.stand(STEP_S) { 5.0 }
        ride.stand(STOP_S + STEP_S) { 9.0 }
        ride.ride(STILL_S) { 9.0 }
        assertEquals("it waits", before, ride.trimmed())
        ride.ride(6 * STEP_S) { 9.0 }
        assertEquals("the temperature has settled", 9.0, ride.highest()!!, 0.0)
        assertEquals(5.0, ride.lowest()!!, 0.0)
    }

    /** A red light or a photo: nothing counts at the stop, and the ride goes on after it. */
    @Test
    fun aShortStopDoesNotStartTheWaitAgain() {
        val ride = Ride()
        ride.ride(1_200) { 5.0 }
        ride.stand(STEP_S) { 5.0 }
        ride.stand(STOP_S - 3 * STEP_S) { 9.0 }
        assertEquals("nothing counts at a stop", 5.0, ride.highest()!!, 0.0)
        ride.ride(ROLLING_S + 3 * STEP_S) { 9.0 }
        assertEquals("and the ride goes on after it", 9.0, ride.highest()!!, 0.0)
    }

    /** Two short stops with a ride between them are no long one. */
    @Test
    fun shortStopsDoNotAddUp() {
        val ride = Ride()
        ride.ride(1_200) { 5.0 }
        repeat(4) {
            ride.stand(STOP_S / 2) { 5.0 }
            ride.ride(ROLLING_S + 2 * STEP_S) { 5.0 }
        }
        ride.ride(2 * STEP_S) { 7.0 }
        assertEquals(7.0, ride.highest()!!, 0.0)
    }

    /** Pushing the bike up a wall is no riding, a slow climb is. */
    @Test
    fun aSlowClimbIsRiding() {
        val ride = Ride()
        ride.ride(1_200, mps = 1.6) { 5.0 }
        assertEquals(5.0, ride.highest()!!, 0.0)
        val pushing = Ride()
        pushing.ride(1_200, mps = 1.2) { 5.0 }
        assertNull(pushing.highest())
    }

    /**
     * Where the trim guesses wrong: down from a cold pass into a warm valley after a stop. The
     * valley counts, the degrees on the way down do not.
     */
    @Test
    fun aDescentAfterAStopLeavesItsDegreesOut() {
        val ride = Ride()
        ride.ride(1_800) { 2.0 }
        ride.stand(600) { 2.0 }
        ride.ride(900) { 2.0 + it * 20.0 / 900 }
        assertEquals("on the way down", 2.0, ride.highest()!!, 0.0)
        ride.ride(1_200) { 22.0 }
        assertEquals("in the valley", 22.0, ride.highest()!!, 0.0)
        assertEquals(22.0, ride.all().second!!, 0.0)
    }

    // ---- the trim: on the road ----

    /** A cold valley or a fast descent: once it counts, the lowest is never above what shows. */
    @Test
    fun aQuickChangeOnTheRoadCountsAtOnce() {
        val ride = Ride()
        ride.ride(600) { 15.0 }
        ride.ride(60) { 15.0 - it / 10 }
        assertEquals("with the second it shows", 9.0, ride.all().first!!, 0.0)
        ride.ride(STEP_S) { 9.0 }
        assertEquals("with the next step", 9.0, ride.lowest()!!, 0.0)
        assertEquals(15.0, ride.highest()!!, 0.0)
    }

    /** A road up and down a valley changes by some degrees: that has settled. More has not. */
    @Test
    fun fiveDegreesHaveSettledAndASixthStartsTheWaitAgain() {
        val hills = Ride()
        hills.ride(STILL_S + 2 * STEP_S) { 7.0 + it / 10 % 6 }
        assertNotNull(hills.lowest())
        val falling = Ride()
        falling.ride(STILL_S - STEP_S) { 7.0 + it / 10 % 6 }
        falling.ride(STILL_S - STEP_S) { 6.0 }
        assertNull(falling.lowest())
    }

    @Test
    fun theAverageIsOverTheTimeOfRiding() {
        val ride = Ride()
        ride.ride(STILL_S + STEP_S) { 10.0 }
        ride.ride(900) { 10.0 }
        ride.ride(900) { 20.0 }
        assertEquals(15.0, ride.average()!!, 0.05)
    }

    // ---- the memory ----

    /** The values are worked out side by side: the same moment never counts twice. */
    @Test
    fun theSameInputsTwiceChangeNothing() {
        val ride = Ride()
        ride.ride(1_000) { 10.0 }
        val once = ride.memory
        for (calc in listOf(AirCalcs.LOWEST, AirCalcs.HIGHEST, AirCalcs.AVERAGE)) {
            assertEquals(once, calc.air(ride.inputs(10.0)))
            assertEquals(once, calc.trimmed!!.air(ride.inputs(10.0)))
        }
    }

    /** One value can still hold the time and the distance of a moment ago. */
    @Test
    fun aValueThatIsAMomentBehindDoesNotDropTheMemory() {
        val ride = Ride()
        ride.ride(1_000) { 10.0 }
        val now = ride.memory
        ride.timeMs -= 2_000
        ride.metres -= 14
        assertEquals(now, AirCalcs.AVERAGE.air(ride.inputs(10.0)))
    }

    /** The distance comes a moment after the time: a step is long enough to ride on. */
    @Test
    fun aDistanceThatIsASecondLateIsStillRiding() {
        val ride = Ride()
        ride.ride(1_200, mps = 4.0) { 10.0 }
        ride.pass(STEP_S)
        ride.metres += 4.0 * (STEP_S - 1)
        ride.see(12.0)
        assertEquals(12.0, ride.highest()!!, 0.0)
    }

    @Test
    fun aRestartGoesOnFromTheMemory() {
        val ride = Ride()
        ride.ride(1_000) { 10.0 }
        val next = Ride(ride.memory).apply {
            metres = ride.metres + 300
            timeMs = ride.timeMs + 40_000
            wallMs = ride.wallMs + 40_000
        }
        next.ride(2 * STEP_S) { 8.0 }
        assertEquals(8.0, next.lowest()!!, 0.0)
        assertEquals(10.0, next.highest()!!, 0.0)
    }

    @Test
    fun theMemoryOfAnotherRideIsVoid() {
        val old = Ride().apply { ride(1_000) { 25.0 } }
        val fresh = Ride(old.memory).apply { wallMs = old.wallMs + 3_600_000 }
        fresh.ride(2 * STEP_S) { 3.0 }
        assertNull("a ride that begins", fresh.highest())
        assertEquals(3.0, fresh.all().second!!, 0.0)
        val later = Ride(old.memory).apply {
            metres = old.metres + 20_000
            timeMs = old.timeMs + 600_000
            wallMs = old.wallMs + 86_400_000
        }
        later.ride(2 * STEP_S) { 3.0 }
        assertNull("a ride that is further on already", later.highest())
        assertEquals(3.0, later.all().second!!, 0.0)
    }

    @Test
    fun theMemoryIsTakenOnARecordedRideOnlyAndClearedAfterIt() {
        val ride = Ride().apply { phase = RidePhase.PAUSED }
        ride.see(10.0)
        assertNull(ride.memory)
        ride.phase = RidePhase.RECORDING
        ride.see(10.0)
        assertNotNull(ride.memory)
        ride.phase = RidePhase.IDLE
        ride.see(10.0)
        assertNull(ride.memory)
    }

    /** The first fix sets a clock that was wrong: that is no other ride. */
    @Test
    fun aClockThatIsSetOnTheWayKeepsTheMemory() {
        val ride = Ride().apply { since = BootTime(boot = 7, upMs = 50_000) }
        ride.ride(1_000) { 10.0 }
        ride.wallMs += 86_400_000
        ride.ride(2 * STEP_S) { 10.0 }
        ride.ride(600) { 12.0 }
        assertEquals(10.0, ride.lowest()!!, 0.0)
        assertEquals(10.0, ride.all().first!!, 0.0)
        val next = Ride(ride.memory).apply {
            metres = ride.metres + 300
            timeMs = ride.timeMs + 40_000
            wallMs = ride.wallMs + 40_000
            since = BootTime(boot = 8, upMs = 20_000)
        }
        next.ride(2 * STEP_S) { 12.0 }
        assertEquals("over a restart of the device", 10.0, next.lowest()!!, 0.0)
    }

    /** Without a distance there is no telling a stop: only a field without the trim counts. */
    @Test
    fun withoutADistanceTheTrimWaitsAndTheRestCounts() {
        val ride = Ride().apply { knowsDistance = false }
        ride.ride(900) { 10.0 }
        assertEquals(Triple(10.0, 10.0, 10.0), ride.all())
        assertNull(ride.highest())
        ride.knowsDistance = true
        ride.ride(900) { 11.0 }
        val before = ride.trimmed()
        assertEquals(Triple(11.0, 11.0, 11.0), before)
        ride.knowsDistance = false
        ride.ride(60) { 11.0 }
        ride.knowsDistance = true
        ride.ride(2 * STEP_S) { 11.0 }
        assertEquals("a gap of the way is no stop", 0L, ride.memory!!.stoodMs)
        for (calc in listOf(AirCalcs.LOWEST, AirCalcs.HIGHEST, AirCalcs.AVERAGE)) {
            assertFalse(DISTANCE in calc.inputs)
            assertTrue(DISTANCE in calc.alsoReads && DISTANCE in calc.trimmed!!.inputs)
        }
    }

    /** Without one of its streams nothing is counted, and nothing is lost. */
    @Test
    fun aStreamWithoutANumberKeepsTheMemory() {
        val ride = Ride()
        ride.ride(1_000) { 10.0 }
        val before = ride.memory
        ride.pass(STEP_S)
        ride.metres += 7 * STEP_S
        ride.see(null)
        assertEquals(before, ride.memory)
    }

    /** What the temperature was in a gap of the streams nobody knows. */
    @Test
    fun aGapCountsNoMoreThanItsLongestStep() {
        val ride = Ride()
        ride.ride(1_000) { 10.0 }
        val before = ride.memory!!
        ride.pass(120)
        ride.metres += 800
        ride.see(10.0)
        val after = ride.memory!!
        assertEquals(AirCalcs.LONGEST_MS, after.all.countedMs - before.all.countedMs)
        assertEquals(AirCalcs.LONGEST_MS, after.trimmed.countedMs - before.trimmed.countedMs)
    }

    private companion object {
        const val STILL_S = (AirCalcs.STILL_MS / 1_000).toInt()
        const val STOP_S = (AirCalcs.STOP_MS / 1_000).toInt()
        const val STEP_S = (AirCalcs.STEP_MS / 1_000).toInt()
        const val ROLLING_S = (AirCalcs.ROLLING_MS / 1_000).toInt()

        /** How fast a case takes the temperature of the air, in s. */
        const val TAU_S = 360.0

        val AIR = SourceDef.Stream("TYPE_TEMPERATURE_ID", "FIELD_TEMPERATURE_ID")
        val DISTANCE = SourceDef.Stream("TYPE_DISTANCE_ID", "FIELD_DISTANCE_ID")
        val TIME = SourceDef.Stream("TYPE_RIDE_TIME_ID", "FIELD_RIDE_TIME_ID")

        fun point(of: SourceDef.Stream, value: Double) =
            StreamSample.Streaming(mapOf(of.fieldId to value))

        fun cooling(from: Double, to: Double, seconds: Int): Double =
            (to + (from - to) * exp(-seconds / TAU_S)).roundToInt().toDouble()
    }
}

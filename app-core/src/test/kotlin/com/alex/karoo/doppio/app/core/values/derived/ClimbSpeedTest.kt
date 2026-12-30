package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The average speed on a climb (KE-233): where a climb begins, and what counts from there. */
class ClimbSpeedTest {
    /** 40 km and two hours into the ride. */
    private val foot = ClimbStart(distanceM = 40_000.0, movingMs = 7_200_000)

    @Test
    fun itIsTheMetresOfTheClimbOverItsMovingTime() {
        // 1.2 km in 6 minutes: 12 km/h, whatever the ride's own average is.
        val reading = ClimbSpeed.compute(at(1_200.0, 360, climb = foot))
        assertEquals(12.0, (reading as Reading.Live).value * KMH_PER_MS, 1e-9)
    }

    /** The first sample on a climb is its start, and the first metres have no number. */
    @Test
    fun aClimbBeginsWhereTheRiderIsSeenOnItFirst() {
        val first = at(8.0, 3)
        val start = ClimbSpeed.climb(first)
        assertEquals(ClimbStart(40_008.0, 7_203_000), start)
        assertEquals(NO_NUMBER, ClimbSpeed.compute(first))
        assertEquals(NO_NUMBER, ClimbSpeed.compute(at(57.0, 18, climb = start)))
        assertTrue(ClimbSpeed.compute(at(58.0, 18, climb = start)) is Reading.Live)
        assertEquals(start, ClimbSpeed.climb(at(1_200.0, 360, climb = start)))
    }

    /** The Karoo can move the foot of a climb the rider is on: up to a point it is the same. */
    @Test
    fun anotherClimbBeginsWhereItsFootIsPastTheLastOne() {
        val joined = at(2_000.0, 600, onClimb = 9_000.0, climb = foot)
        assertEquals(foot, ClimbSpeed.climb(joined))
        val moved = at(2_000.0, 600, onClimb = 1_700.0, climb = foot)
        assertEquals(foot, ClimbSpeed.climb(moved))
        val next = at(2_000.0, 600, onClimb = 10.0, climb = foot)
        assertEquals(ClimbStart(42_000.0, 7_800_000), ClimbSpeed.climb(next))
        assertEquals(NO_NUMBER, ClimbSpeed.compute(next))
    }

    /** A wheel that counts 3 % too much, or a way to a viewpoint and back, is no other climb. */
    @Test
    fun whatIsRiddenMoreThanTheClimbKeepsItsStart() {
        val long = at(12_400.0, 3_600, onClimb = 12_000.0, climb = foot)
        assertEquals(foot, ClimbSpeed.climb(long))
        assertTrue(ClimbSpeed.compute(long) is Reading.Live)
        val aside = at(3_400.0, 1_200, onClimb = 3_000.0, climb = foot)
        assertEquals(foot, ClimbSpeed.climb(aside))
        val downAndUp = at(3_500.0, 1_300, onClimb = 2_400.0, climb = foot)
        assertEquals(foot, ClimbSpeed.climb(downAndUp))
    }

    /** The next climb is another one from its foot, and also where it is seen higher up first. */
    @Test
    fun theNextClimbIsAnotherOneWhereverItIsSeenFirst() {
        val seenAtItsFoot = at(1_400.0, 420, onClimb = 0.0, climb = foot)
        assertEquals(ClimbStart(41_400.0, 7_620_000), ClimbSpeed.climb(seenAtItsFoot))
        val seenHigherUp = at(2_900.0, 900, onClimb = 1_500.0, climb = foot)
        assertEquals(ClimbStart(42_900.0, 8_100_000), ClimbSpeed.climb(seenHigherUp))
    }

    /** Past the top the start stays, for a climb that goes on, and there is no number of now. */
    @Test
    fun offTheClimbTheRideDoesNotCount() {
        val off = at(5_000.0, 900, onClimb = null, climb = foot)
        assertEquals(foot, ClimbSpeed.climb(off))
        assertEquals(NO_NUMBER, ClimbSpeed.compute(off))
        assertNull(ClimbSpeed.climb(off.copy(climb = null)))
    }

    @Test
    fun aStartOfAnotherRideIsNone() {
        val now = at(100.0, 30)
        val further = now.copy(climb = ClimbStart(80_000.0, 100_000))
        assertEquals(ClimbStart(40_100.0, 7_230_000), ClimbSpeed.climb(further))
        val longer = now.copy(climb = ClimbStart(1_000.0, 20_000_000))
        assertEquals(ClimbStart(40_100.0, 7_230_000), ClimbSpeed.climb(longer))
        assertNull(ClimbSpeed.climb(now.copy(ride = RidePhase.IDLE, climb = foot)))
    }

    /** A pause keeps the start, and begins no climb. */
    @Test
    fun aPauseBeginsNoClimb() {
        val paused = at(100.0, 30, climb = foot).copy(ride = RidePhase.PAUSED)
        assertEquals(foot, ClimbSpeed.climb(paused))
        assertNull(ClimbSpeed.climb(paused.copy(climb = null)))
    }

    @Test
    fun withoutOneOfItsStreamsTheStartStays() {
        val all = at(1_200.0, 360, climb = foot)
        for (gone in ClimbSpeed.inputs) {
            val some = all.copy(samples = all.samples - gone.typeId)
            assertEquals(gone.typeId, foot, ClimbSpeed.climb(some))
            assertEquals(gone.typeId, NO_NUMBER, ClimbSpeed.compute(some))
        }
        assertEquals(foot, ClimbSpeed.climb(all))
    }

    @Test
    fun theCatalogueReachesIt() {
        val source = rowOf(ValueIds.DOPPIO_CLIMB_AVG_SPEED).source as SourceDef.Derived
        assertSame(ClimbSpeed, DerivedTable.of(source.calc))
        assertTrue(ClimbSpeed.keepsMemory)
    }

    /**
     * [metres] and [seconds] of moving after [foot]. The Karoo says the rider is [onClimb] metres
     * from the climb's foot; `null`: on no climb.
     */
    private fun at(
        metres: Double,
        seconds: Int,
        onClimb: Double? = metres,
        climb: ClimbStart? = null,
    ): DerivedInputs {
        val (_, distance, moving) = ClimbSpeed.inputs
        val points = listOf(
            distance to foot.distanceM + metres,
            moving to foot.movingMs + seconds * 1_000.0,
        )
        val samples = points.associate { (stream, number) ->
            stream.typeId to StreamSample.Streaming(mapOf(stream.fieldId to number))
        }
        val climbing = ClimbSpeed.inputs.first()
        val onIt = onClimb?.let { StreamSample.Streaming(mapOf(climbing.fieldId to it)) }
        return DerivedInputs(
            samples = samples + (climbing.typeId to (onIt ?: StreamSample.NotAvailable)),
            nav = NavSnapshot(NavKind.ROUTE, null, reversed = false, poiDistancesM = emptyList()),
            ride = RidePhase.RECORDING,
            memory = null,
            nowMs = 0,
            sinceBoot = null,
            climb = climb,
        )
    }

    private companion object {
        const val KMH_PER_MS = 3.6
        val NO_NUMBER = Reading.NoData(Why.OFF_CLIMB)
    }
}

package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The four climb values: the numbers, the cases without one, and the streams they read. */
class ClimbCalcsTest {
    private val distance = stream(ValueIds.DISTANCE_TO_TOP)
    private val elevation = stream(ValueIds.ELEVATION_TO_TOP)
    private val speed = stream(ValueIds.AVERAGE_SPEED)
    private val clock = stream(ValueIds.CLOCK_TIME)

    /** The climb's own stream: what is below the rider and what is above. */
    private val below =
        SourceDef.Stream(DerivedSdkIds.TYPE_CLIMB, DerivedSdkIds.FIELD_ELEVATION_FROM_BOTTOM)
    private val above = SourceDef.Stream(DerivedSdkIds.TYPE_CLIMB, elevation.fieldId)
    private val ahead = SourceDef.Stream(DerivedSdkIds.TYPE_CLIMB, distance.fieldId)

    /** 133 m up over 1.8 km, at 5 m/s, at 17:00, 77 m above the bottom: a climb of 210 m. */
    private val onAClimb = mapOf(
        distance to 1_800.0,
        elevation to 133.0,
        speed to 5.0,
        clock to FIVE_PM,
        below to 77.0,
        above to 133.0,
        ahead to 1_800.0,
    )

    private val calcs = mapOf(
        ValueIds.DOPPIO_GRADE_TO_TOP to ClimbCalcs.GRADE_TO_TOP,
        ValueIds.DOPPIO_CLIMB_HEIGHT to ClimbCalcs.CLIMB_HEIGHT,
        ValueIds.DOPPIO_TIME_TO_TOP to ClimbCalcs.TIME_TO_TOP,
        ValueIds.DOPPIO_ETA_AT_TOP to ClimbCalcs.ETA_AT_TOP,
    )

    // GRADE TO TOP

    @Test
    fun theGradeIsTheHeightOverTheDistance() {
        val reading = ClimbCalcs.GRADE_TO_TOP.compute(inputs(onAClimb))
        assertEquals(7.3889, number(reading), 0.0001)
        assertEquals("7.4", text(ValueIds.DOPPIO_GRADE_TO_TOP, reading))
    }

    /** "Under 50 m" has no number. 50 m itself has one. */
    @Test
    fun theGradeEndsFiftyMetresBeforeTheTop() {
        assertEquals(50.0, ClimbCalcs.GRADE_GUARD_M, 0.0)
        val at = onAClimb + (above to 4.0)
        assertEquals(8.0, number(grade(at + (ahead to 50.0))), 1e-9)
        for (metres in listOf(49.9, 1.0, 0.0, -0.0, -60.0)) {
            assertEquals("$metres m", OFF_CLIMB, grade(at + (ahead to metres)))
        }
        assertEquals(OFF_CLIMB, grade(at + mapOf(ahead to 0.0, above to 0.0)))
    }

    /**
     * Both numbers are of one point. The streams of their own come one after the other: 80 m
     * before the top of a climb of 6 % the new height over the old distance would be 5.4 %.
     */
    @Test
    fun theGradeIsOfOneMoment() {
        val at = onAClimb + mapOf(ahead to 80.0, above to 4.8)
        for (late in listOf(88.0, 80.0)) for (height in listOf(5.28, 4.8)) {
            val streams = mapOf(distance to late, elevation to height)
            assertEquals(6.0, number(grade(at + streams)), 1e-9)
        }
    }

    @Test
    fun aTopThatIsNotHigherHasAGradeToo() {
        assertEquals(0.0, number(grade(onAClimb + (above to 0.0))), 0.0)
        assertEquals(-1.0, number(grade(onAClimb + (above to -18.0))), 1e-9)
    }

    // CLIMB HEIGHT

    /** The whole climb: it stays the same while the rider climbs it. */
    @Test
    fun theHeightIsWhatIsBelowAndWhatIsAbove() {
        for (metres in listOf(0.0, 77.0, 133.7, 210.0)) {
            val at = onAClimb + mapOf(below to metres, above to 210.0 - metres)
            assertEquals(210.0, number(ClimbCalcs.CLIMB_HEIGHT.compute(inputs(at))), 1e-9)
        }
        val reading = ClimbCalcs.CLIMB_HEIGHT.compute(inputs(onAClimb))
        assertEquals("210", text(ValueIds.DOPPIO_CLIMB_HEIGHT, reading))
    }

    /** The climb's point has the rider's own height too, under a name that sounds right. */
    @Test
    fun theHeightIsReadByItsKeys() {
        val point = mapOf(
            distance.fieldId to 1_800.0,
            "FIELD_CLIMB_ELEVATION_ID" to 1_240.0,
            below.fieldId to 77.0,
            above.fieldId to 133.0,
        )
        fun height(values: Map<String, Double>) = ClimbCalcs.CLIMB_HEIGHT.compute(
            raw(mapOf(DerivedSdkIds.TYPE_CLIMB to StreamSample.Streaming(values))),
        )
        assertEquals(Reading.Live(210.0), height(point))
        assertEquals(OFF_CLIMB, height(point - below.fieldId))
        assertEquals(OFF_CLIMB, height(point - above.fieldId))
    }

    // TIME TO TOP

    @Test
    fun theTimeIsTheDistanceOverTheAverageSpeed() {
        val reading = ClimbCalcs.TIME_TO_TOP.compute(inputs(onAClimb))
        assertEquals(Reading.Live(6 * MINUTE), reading)
        assertEquals("6:00", text(ValueIds.DOPPIO_TIME_TO_TOP, reading))
    }

    /** A rider who rolled a few metres and stands has an average, and no way to be anywhere. */
    @Test
    fun underAWalkThereIsNoTime() {
        val slowest = onAClimb + (speed to ClimbCalcs.MIN_SPEED)
        assertEquals(Reading.Live(30 * MINUTE), time(slowest))
        assertEquals(Reading.Live(FIVE_PM + 30 * MINUTE), eta(slowest))
        for (metresPerSecond in listOf(0.999, 0.14, 0.0, -0.0, -5.0)) {
            val at = onAClimb + (speed to metresPerSecond)
            assertEquals("$metresPerSecond m/s", OFF_CLIMB, time(at))
            assertEquals("$metresPerSecond m/s", OFF_CLIMB, eta(at))
        }
        assertEquals(OFF_CLIMB, time(onAClimb - speed))
        assertEquals(OFF_CLIMB, eta(onAClimb - speed))
    }

    /** The guard is the grade's alone: the last 50 m take their time. */
    @Test
    fun theTimeCountsDownToTheTopAndEndsPastIt() {
        assertEquals(Reading.Live(8_000.0), time(onAClimb + (distance to 40.0)))
        assertEquals(Reading.Live(0.0), time(onAClimb + (distance to 0.0)))
        assertEquals(Reading.Live(FIVE_PM), eta(onAClimb + (distance to 0.0)))
        assertEquals(OFF_CLIMB, time(onAClimb + (distance to -1.0)))
        assertEquals(OFF_CLIMB, eta(onAClimb + (distance to -1.0)))
    }

    // ETA AT TOP

    @Test
    fun theEtaIsTheClockPlusTheTime() {
        val reading = ClimbCalcs.ETA_AT_TOP.compute(inputs(onAClimb))
        assertEquals(Reading.Live(FIVE_PM + 6 * MINUTE), reading)
        assertEquals("17:06", text(ValueIds.DOPPIO_ETA_AT_TOP, reading))
    }

    /** The ETA is an instant, as the clock is: it keeps its day, and only its text wraps. */
    @Test
    fun theEtaKeepsItsDayAndItsTextWrapsAtMidnight() {
        val midnight = 24 * 60 * MINUTE
        val before = eta(onAClimb + (clock to midnight - 6 * MINUTE - 1_000))
        assertEquals(Reading.Live(midnight - 1_000), before)
        assertEquals("23:59", text(ValueIds.DOPPIO_ETA_AT_TOP, before))
        val atMidnight = eta(onAClimb + (clock to midnight - 6 * MINUTE))
        assertEquals(Reading.Live(midnight), atMidnight)
        assertEquals("00:00", text(ValueIds.DOPPIO_ETA_AT_TOP, atMidnight))
        val late = eta(onAClimb + (clock to midnight - 2 * MINUTE))
        assertEquals(Reading.Live(midnight + 4 * MINUTE), late)
        assertEquals("00:04", text(ValueIds.DOPPIO_ETA_AT_TOP, late))
        // 64 hours from 17:00, for a top nobody rides to: the third midnight is past.
        val slow = eta(onAClimb + mapOf(speed to 1.0, distance to 64 * 3_600.0))
        assertEquals(Reading.Live(FIVE_PM + 64 * 60 * MINUTE), slow)
        assertEquals("09:00", text(ValueIds.DOPPIO_ETA_AT_TOP, slow))
    }

    /** 1,801 m at 8 m/s are 225.125 s. Only the shown text is cut to its unit. */
    @Test
    fun theTimeAndTheEtaAreNotRounded() {
        val at = onAClimb + mapOf(distance to 1_801.0, speed to 8.0, clock to FIVE_PM + 250)
        assertEquals(Reading.Live(225_125.0), time(at))
        assertEquals(Reading.Live(FIVE_PM + 225_375), eta(at))
    }

    @Test
    fun withoutAClockOrADistanceThereIsNoEta() {
        assertEquals(OFF_CLIMB, eta(onAClimb - clock))
        assertEquals(OFF_CLIMB, eta(onAClimb - distance))
    }

    // Every calculation

    /** Each input of each value, in every way a stream has no number. */
    @Test
    fun aMissingInputIsOffTheClimb() {
        for ((id, calc) in calcs) {
            assertTrue(id.value, calc.compute(inputs(onAClimb)) is Reading.Live)
            for (input in calc.inputs) {
                val whole = inputs(onAClimb).samples
                val where = "${id.value}, ${input.typeId}"
                assertEquals(where, OFF_CLIMB, calc.compute(raw(whole - input.typeId)))
                for (sample in NO_NUMBER + notFinite(input)) {
                    val reading = calc.compute(raw(whole + (input.typeId to sample)))
                    assertEquals("$where: $sample", OFF_CLIMB, reading)
                }
            }
            assertEquals(id.value, OFF_CLIMB, calc.compute(raw(emptyMap())))
        }
    }

    /** The type tells the streams apart: the climb's point carries the same keys. */
    @Test
    fun aNumberOfAnotherStreamIsNotRead() {
        val point = StreamSample.Streaming(onAClimb.mapKeys { (stream, _) -> stream.fieldId })
        for ((id, calc) in calcs) {
            for (input in calc.inputs) {
                val elsewhere = inputs(onAClimb).samples.mapValues { (type, _) ->
                    if (type == input.typeId) StreamSample.Streaming(emptyMap()) else point
                }
                val where = "${id.value}, ${input.typeId}"
                assertEquals(where, OFF_CLIMB, calc.compute(raw(elsewhere)))
            }
        }
    }

    /** No numbers of the inputs make a division by zero, or an answer that is not finite. */
    @Test
    fun anAnswerIsAFiniteNumberOrOffTheClimb() {
        val numbers = listOf(
            -1.0, -0.0, 0.0, Double.MIN_VALUE, 49.9, 50.0, 1_800.0, Double.MAX_VALUE, null,
        )
        for (a in numbers) for (b in numbers) for (c in numbers) for (d in numbers) {
            val given = mapOf(
                distance to a, elevation to b, speed to c, clock to d, below to d, above to b,
                ahead to a,
            )
            val point = inputs(given.mapNotNull { (key, n) -> n?.let { key to it } }.toMap())
            for ((id, calc) in calcs) {
                val reading = calc.compute(point)
                val finite = reading is Reading.Live && reading.value.isFinite()
                assertTrue("${id.value} of $given: $reading", finite || reading == OFF_CLIMB)
            }
        }
    }

    @Test
    fun eachValueReadsItsStreams() {
        assertEquals(listOf(above, ahead), ClimbCalcs.GRADE_TO_TOP.inputs)
        assertEquals(listOf(below, above), ClimbCalcs.CLIMB_HEIGHT.inputs)
        assertEquals(listOf(distance, speed), ClimbCalcs.TIME_TO_TOP.inputs)
        assertEquals(listOf(clock, distance, speed), ClimbCalcs.ETA_AT_TOP.inputs)
        assertEquals(ValueIds.AVERAGE_SPEED, ClimbCalcs.SPEED_MODEL)
    }

    /** The caller collects the streams a value names, and no others. */
    @Test
    fun aValueNeedsNoOtherStreams() {
        val all = inputs(onAClimb)
        for ((id, calc) in calcs) {
            val named = calc.inputs.map { it.typeId }.toSet()
            val reading = calc.compute(raw(all.samples.filterKeys { it in named }))
            assertTrue("${id.value}: $reading", reading is Reading.Live)
            assertEquals(id.value, calc.compute(all), reading)
        }
    }

    @Test
    fun theCatalogueReachesTheCalculations() {
        for ((id, calc) in calcs) {
            val source = row(id).source as SourceDef.Derived
            assertSame(id.value, calc, DerivedTable.of(source.calc))
        }
    }

    @Test
    fun noClimbValueKeepsMemory() {
        val memory = RideMemory(batteryPct = 90.0, rideTimeMs = 1, wallMs = 2)
        for ((id, calc) in calcs) {
            assertFalse(id.value, calc.keepsMemory)
            assertNull(id.value, calc.memory(inputs(onAClimb)))
            assertSame(id.value, memory, calc.memory(inputs(onAClimb).copy(memory = memory)))
        }
    }

    private fun grade(numbers: Map<SourceDef.Stream, Double>) =
        ClimbCalcs.GRADE_TO_TOP.compute(inputs(numbers))

    private fun time(numbers: Map<SourceDef.Stream, Double>) =
        ClimbCalcs.TIME_TO_TOP.compute(inputs(numbers))

    private fun eta(numbers: Map<SourceDef.Stream, Double>) =
        ClimbCalcs.ETA_AT_TOP.compute(inputs(numbers))

    private fun inputs(numbers: Map<SourceDef.Stream, Double>): DerivedInputs =
        raw(
            numbers.entries.groupBy({ it.key.typeId }) { it.key.fieldId to it.value }
                .mapValues { (_, keys) -> StreamSample.Streaming(keys.toMap()) },
        )

    private fun raw(samples: Map<String, StreamSample>) = DerivedInputs(
        samples = samples,
        nav = NavSnapshot(NavKind.IDLE, null, reversed = false, poiDistancesM = emptyList()),
        ride = RidePhase.RECORDING,
        memory = null,
        nowMs = 0,
        sinceBoot = null,
    )

    private fun number(reading: Reading): Double = (reading as Reading.Live).value

    private fun text(id: ValueId, reading: Reading): String {
        val units = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)
        val live = reading as Reading.Live
        val shown = Formatter.format(row(id), live, units, clock24h = true, zone = UTC)
        return (shown as Shown.Text).text
    }

    private fun notFinite(input: SourceDef.Stream): List<StreamSample> =
        listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)
            .map { point(input, it) }

    private fun point(stream: SourceDef.Stream, number: Double) =
        StreamSample.Streaming(mapOf(stream.fieldId to number))

    private fun row(id: ValueId): ValueDef = ValueTableGen.rows.first { it.id == id }

    private fun stream(id: ValueId) = row(id).source as SourceDef.Stream

    private companion object {
        val OFF_CLIMB = Reading.NoData(Why.OFF_CLIMB)

        const val MINUTE = 60_000.0
        const val FIVE_PM = 17 * 60 * MINUTE

        /** The samples without a number, the point without the key last. */
        val NO_NUMBER = listOf(
            StreamSample.Searching,
            StreamSample.Idle,
            StreamSample.NotAvailable,
            StreamSample.Streaming(emptyMap()),
        )
    }
}

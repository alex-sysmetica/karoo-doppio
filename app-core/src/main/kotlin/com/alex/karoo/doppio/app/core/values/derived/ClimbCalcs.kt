package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.format.RawUnit
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.Why

/**
 * The climb calculations. Each works in base units and answers in the raw unit of its own value,
 * unrounded. Whatever keeps it from a number is `NoData(OFF_CLIMB)`: an input without one, a top
 * too near, no speed. Nothing is held here: a sample that is not a point has no number now.
 */
object ClimbCalcs {
    /**
     * Nearer to the top than this, in m, GRADE TO TOP has no number: over the last metres a small
     * error in the height is a large one in the grade.
     */
    const val GRADE_GUARD_M = 50.0

    /** The speed that TIME TO TOP and ETA AT TOP count on: the stream of this value. */
    val SPEED_MODEL: ValueId = ValueIds.AVERAGE_SPEED

    /**
     * Under this average, in m/s, nobody can say how long the way takes: a rider who rolled a few
     * metres and stands has one near 0, and the time is a day (KE-224).
     */
    internal const val MIN_SPEED = 1.0

    private val distanceToTop = StreamInput.of(ValueIds.DISTANCE_TO_TOP)
    private val elevationToTop = StreamInput.of(ValueIds.ELEVATION_TO_TOP)
    private val speed = StreamInput.of(SPEED_MODEL)
    private val clock = StreamInput.of(ValueIds.CLOCK_TIME)

    /**
     * What the climb has below the rider and above, both from its own stream, so they are of one
     * moment. No catalogue row holds the first. The stream's CLIMB_ELEVATION is no height of the
     * climb: it is the rider's height above the sea (KE-186).
     */
    private val climbBelow = StreamInput(
        SourceDef.Stream(DerivedSdkIds.TYPE_CLIMB, DerivedSdkIds.FIELD_ELEVATION_FROM_BOTTOM),
        RawUnits.ELEVATION,
    )
    private val climbAbove = StreamInput(
        SourceDef.Stream(DerivedSdkIds.TYPE_CLIMB, elevationToTop.stream.fieldId),
        RawUnits.ELEVATION,
    )

    /** How far it is to the top, from the climb's own stream too. */
    private val climbAhead = StreamInput(
        SourceDef.Stream(DerivedSdkIds.TYPE_CLIMB, distanceToTop.stream.fieldId),
        RawUnits.DISTANCE,
    )

    /**
     * The mean grade from here to the top. Below zero where the top is the lower end. Both numbers
     * are of one point: from the two streams of their own, one comes a moment after the other, and
     * near the top the new height over the old distance is another grade (KE-224).
     */
    val GRADE_TO_TOP: DerivedCalc =
        Calc(ValueIds.DOPPIO_GRADE_TO_TOP, climbAbove, climbAhead) { i ->
            val height = climbAbove.read(i)
            val distance = climbAhead.read(i)
            if (height == null || distance == null || distance < GRADE_GUARD_M) {
                null
            } else {
                height / distance * RawUnits.PERCENT_PER_ONE
            }
        }

    /** The height of the whole climb: from its bottom to the rider, and from there to its top. */
    val CLIMB_HEIGHT: DerivedCalc =
        Calc(ValueIds.DOPPIO_CLIMB_HEIGHT, climbBelow, climbAbove) { i ->
            val below = climbBelow.read(i)
            val above = climbAbove.read(i)
            if (below == null || above == null) null else below + above
        }

    val TIME_TO_TOP: DerivedCalc =
        Calc(ValueIds.DOPPIO_TIME_TO_TOP, distanceToTop, speed) { i -> secondsToTop(i) }

    /**
     * The instant the rider is at the top, as the clock is one. The formatter makes it a time of
     * day in the rider's zone, so past midnight it starts again at 0.
     */
    val ETA_AT_TOP: DerivedCalc =
        Calc(ValueIds.DOPPIO_ETA_AT_TOP, clock, distanceToTop, speed) { i ->
            val now = clock.read(i)
            val left = secondsToTop(i)
            if (now == null || left == null) null else now + left
        }

    /** `null` under [MIN_SPEED], and past the top. At the top it is 0. */
    private fun secondsToTop(i: DerivedInputs): Double? {
        val metres = distanceToTop.read(i)?.takeIf { it >= 0 } ?: return null
        val metresPerSecond = speed.read(i)?.takeIf { it >= MIN_SPEED } ?: return null
        return metres / metresPerSecond
    }

    /**
     * The calculation of the value [id]. [base] answers in the base unit of that value, `null`
     * for no data. An answer that is not finite, as over a speed of next to nothing, is none.
     */
    private class Calc(
        id: ValueId,
        vararg inputs: StreamInput,
        private val base: (DerivedInputs) -> Double?,
    ) : DerivedCalc {
        private val unit: RawUnit = RawUnits.of(rowOf(id))

        override val inputs: List<SourceDef.Stream> = inputs.map { it.stream }

        override fun compute(i: DerivedInputs): Reading {
            val raw = base(i)?.let(unit::toRaw)?.takeIf { it.isFinite() }
            return if (raw == null) Reading.NoData(Why.OFF_CLIMB) else Reading.Live(raw)
        }
    }
}

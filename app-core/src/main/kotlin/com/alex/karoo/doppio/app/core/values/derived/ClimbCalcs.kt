package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.format.RawUnit
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.StreamSample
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

    private val distanceToTop = Input.of(ValueIds.DISTANCE_TO_TOP)
    private val elevationToTop = Input.of(ValueIds.ELEVATION_TO_TOP)
    private val speed = Input.of(SPEED_MODEL)
    private val clock = Input.of(ValueIds.CLOCK_TIME)

    /** The height of the whole climb, going by the name of its key. No catalogue row holds it. */
    private val climbElevation = Input(
        SourceDef.Stream(DerivedSdkIds.TYPE_CLIMB, DerivedSdkIds.FIELD_CLIMB_ELEVATION),
        RawUnits.ELEVATION,
    )

    /** The mean grade from here to the top. Below zero where the top is the lower end. */
    val GRADE_TO_TOP: DerivedCalc =
        Calc(ValueIds.DOPPIO_GRADE_TO_TOP, elevationToTop, distanceToTop) { i ->
            val height = elevationToTop.number(i)
            val distance = distanceToTop.number(i)
            if (height == null || distance == null || distance < GRADE_GUARD_M) {
                null
            } else {
                height / distance * RawUnits.PERCENT_PER_ONE
            }
        }

    /** The height of the climb as the Karoo reports it. */
    val CLIMB_HEIGHT: DerivedCalc =
        Calc(ValueIds.DOPPIO_CLIMB_HEIGHT, climbElevation) { i -> climbElevation.number(i) }

    val TIME_TO_TOP: DerivedCalc =
        Calc(ValueIds.DOPPIO_TIME_TO_TOP, distanceToTop, speed) { i -> secondsToTop(i) }

    /**
     * The instant the rider is at the top, as the clock is one. The formatter makes it a time of
     * day in the rider's zone, so past midnight it starts again at 0.
     */
    val ETA_AT_TOP: DerivedCalc =
        Calc(ValueIds.DOPPIO_ETA_AT_TOP, clock, distanceToTop, speed) { i ->
            val now = clock.number(i)
            val left = secondsToTop(i)
            if (now == null || left == null) null else now + left
        }

    /** `null` without a speed above zero, and past the top. At the top it is 0. */
    private fun secondsToTop(i: DerivedInputs): Double? {
        val metres = distanceToTop.number(i)?.takeIf { it >= 0 } ?: return null
        val metresPerSecond = speed.number(i)?.takeIf { it > 0 } ?: return null
        return metres / metresPerSecond
    }

    /** One number of one stream, and what it means. */
    private class Input(val stream: SourceDef.Stream, private val unit: RawUnit) {
        /**
         * The number now, in its base unit. `null` when the stream's sample is not a point, the
         * point is without the key, or the number is not finite.
         */
        fun number(i: DerivedInputs): Double? {
            val point = i.samples[stream.typeId] as? StreamSample.Streaming
            return point?.values?.get(stream.fieldId)?.let(unit::toBase)?.takeIf { it.isFinite() }
        }

        companion object {
            /** The stream of a catalogue value. */
            fun of(id: ValueId): Input = row(id).let { row ->
                Input(row.source as SourceDef.Stream, RawUnits.of(row))
            }
        }
    }

    /**
     * The calculation of the value [id]. [base] answers in the base unit of that value, `null`
     * for no data. An answer that is not finite, as over a speed of next to nothing, is none.
     */
    private class Calc(
        id: ValueId,
        vararg inputs: Input,
        private val base: (DerivedInputs) -> Double?,
    ) : DerivedCalc {
        private val unit: RawUnit = RawUnits.of(row(id))

        override val inputs: List<SourceDef.Stream> = inputs.map { it.stream }

        override fun compute(i: DerivedInputs): Reading {
            val raw = base(i)?.let(unit::toRaw)?.takeIf { it.isFinite() }
            return if (raw == null) Reading.NoData(Why.OFF_CLIMB) else Reading.Live(raw)
        }
    }

    private fun row(id: ValueId): ValueDef = ValueTableGen.rows.first { it.id == id }
}

package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why
import kotlin.math.roundToLong

/**
 * The battery values: how fast the battery empties, and how long it lasts at that rate.
 *
 * Both go over the whole ride: they compare the battery now with [RideMemory], which holds the
 * level and the ride's time when Doppio first saw this ride. Both have no number until
 * [MIN_LOSS_PCT] is lost, and while one of the two streams gives none.
 *
 * The memory is:
 * - taken at the first level and time seen while the ride records;
 * - cleared when the ride is idle;
 * - void when it is of another ride: the ride's time is below the one it holds, or the wall
 *   clock ran ahead of the ride's time by more than [MEMORY_SLACK_MS];
 * - taken again when the battery is above the level it holds, after charging on the way.
 */
object BatteryCalcs {
    /** The value whose stream is the battery's level. */
    val LEVEL: ValueId = ValueIds.BATTERY_PERCENT

    /**
     * The value whose stream is the time the loss is divided by. It must run on in a pause, as the
     * total time does and the recorded time does not: else a long pause makes the memory void.
     */
    val TIME: ValueId = ValueIds.RIDE_TIME

    /** What the battery must lose before the first number, in percent. */
    const val MIN_LOSS_PCT = 1.0

    /** How far the wall clock may run ahead of the ride's time within one ride, in ms. */
    const val MEMORY_SLACK_MS = 300_000L

    private val level = Input(LEVEL)
    private val time = Input(TIME)

    /** The loss in percent per hour, positive while the battery empties. Not rounded. */
    val DRAIN: DerivedCalc = Calc(ValueIds.DOPPIO_DRAIN) { _, lossPerHour -> lossPerHour }

    /** The time until the battery is empty, at the rate of [DRAIN]. */
    val BATTERY_LEFT: DerivedCalc = Calc(ValueIds.DOPPIO_BATTERY_LEFT) { levelPct, lossPerHour ->
        levelPct / lossPerHour * RawUnits.SECONDS_PER_HOUR
    }

    /** The stream of a catalogue row, read in the unit the code works in: percent, seconds. */
    private class Input(id: ValueId) {
        private val row = rowOf(id)
        private val unit = RawUnits.of(row)
        val stream: SourceDef.Stream = row.source as SourceDef.Stream

        /** `null`: the stream gives no number now. Its last one does not count. */
        fun read(i: DerivedInputs): Double? {
            val point = i.samples[stream.typeId] as? StreamSample.Streaming ?: return null
            return point.values[stream.fieldId]?.takeIf { it.isFinite() }?.let(unit::toBase)
        }
    }

    /**
     * The value [id]. [answer] gets the level in percent and the loss in percent per hour, which is
     * above 0, and answers in the base unit of the value.
     */
    private class Calc(
        id: ValueId,
        private val answer: (levelPct: Double, lossPerHour: Double) -> Double,
    ) : DerivedCalc {
        private val unit = RawUnits.of(rowOf(id))
        override val inputs: List<SourceDef.Stream> = listOf(level.stream, time.stream)
        override val keepsMemory: Boolean = true

        override fun memory(i: DerivedInputs): RideMemory? = memoryOf(i)

        /** Goes by the memory of the same inputs, so it does not matter which is asked first. */
        override fun compute(i: DerivedInputs): Reading {
            val start = memoryOf(i) ?: return NO_NUMBER
            val levelPct = level.read(i) ?: return NO_NUMBER
            val timeMs = rideTimeMs(i) ?: return NO_NUMBER
            val lossPct = start.batteryPct - levelPct
            val hours = (timeMs - start.rideTimeMs).toDouble() / MS_PER_HOUR
            // The level can drop before the ride's time moves on: no hour to divide by yet.
            if (lossPct < MIN_LOSS_PCT || hours <= 0) return NO_NUMBER
            return Reading.Live(unit.toRaw(answer(levelPct, lossPct / hours)))
        }
    }

    private fun memoryOf(i: DerivedInputs): RideMemory? {
        if (i.ride == RidePhase.IDLE) return null
        val timeMs = rideTimeMs(i)
        val kept = i.memory?.takeUnless { timeMs != null && it.isVoid(timeMs, i.nowMs) }
        val levelPct = level.read(i)
        if (timeMs == null || levelPct == null) return kept
        val take = if (kept == null) i.ride == RidePhase.RECORDING else levelPct > kept.batteryPct
        return if (take) RideMemory(levelPct, timeMs, i.nowMs) else kept
    }

    /** Of another ride. Within one ride its time and the wall clock move together. */
    private fun RideMemory.isVoid(nowRideTimeMs: Long, nowMs: Long): Boolean {
        val rideMs = nowRideTimeMs - rideTimeMs
        return rideMs < 0 || (nowMs - wallMs) - rideMs > MEMORY_SLACK_MS
    }

    /** In ms whatever the stream's own unit is, as [RideMemory] holds it. */
    private fun rideTimeMs(i: DerivedInputs): Long? =
        time.read(i)?.let { seconds -> (seconds * MS_PER_SECOND).roundToLong() }

    private fun rowOf(id: ValueId): ValueDef = ValueTableGen.rows.first { it.id == id }

    private const val MS_PER_SECOND = 1_000
    private const val MS_PER_HOUR = MS_PER_SECOND * RawUnits.SECONDS_PER_HOUR
    private val NO_NUMBER = Reading.NoData(Why.NOT_YET)
}

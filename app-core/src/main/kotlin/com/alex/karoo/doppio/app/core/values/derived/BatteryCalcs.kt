package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.Why
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * The battery values: how fast the battery empties, and how long it lasts at that rate.
 *
 * The Karoo gives the level in whole percents, so what is lost is only known at the moment the
 * level changes. Both values go by such steps (KE-186). Between two steps the rate stands still
 * and the time left runs down with the ride's time. A loss divided by a time that runs on would
 * make the time left grow until the next step, then fall by hours.
 *
 * The rate is the lower one of two, both up to the last step:
 * - since the first step. It is right on average, but one percent can take half as long as the
 *   next, so with few steps it can be far off;
 * - since the ride's start, with its first percent counted whole. That percent was partly gone when
 *   the ride began, so the battery never empties faster than this. No more than
 *   [LONGEST_FIRST_MS] of that percent count: a device can stand at 100 % on a charger for hours.
 *   The time left then begins too long and comes down with the next percents.
 *
 * Both values have no number until [MIN_LOSS_PCT] is lost after the first step, and while one of
 * the two streams gives none.
 *
 * The memory ([RideMemory]) is:
 * - taken at the first level and time seen while the ride records. The first step is kept beside
 *   it. A level that is [JUMP_PCT] or more below the first one was not seen to change: there is
 *   no first step then, and the ride counts from its start only;
 * - cleared when the ride is idle;
 * - void when it is of another ride: the ride's time is below the one it holds, or the clock
 *   and the ride's time are more than [MEMORY_SLACK_MS] apart since it was taken. The clock is
 *   the time since the device started, which no time setting moves. Only for a memory from
 *   before a restart of the device is it the wall clock;
 * - taken again when the battery was charged on the way: it is [JUMP_PCT] or more above the last
 *   step, or back at the level the count began with, which can be a full battery. Any other rise
 *   of one percent can be the battery at rest. A rise within [SETTLE_MS] of a step counts after
 *   that: each value has its own last level, so for a moment one can still hold the level from
 *   before a step that the other has written down. A step within [SETTLE_MS] of the count's start
 *   gets no such time, as it can be the level from before a charge.
 */
object BatteryCalcs {
    /** The value whose stream is the battery's level. */
    val LEVEL: ValueId = ValueIds.BATTERY_PERCENT

    /**
     * The value whose stream is the time the loss is divided by. It must run on in a pause, as the
     * total time does and the recorded time does not: else a long pause makes the memory void.
     */
    val TIME: ValueId = ValueIds.RIDE_TIME

    /** What the battery must lose after its first step before the first number, in percent. */
    const val MIN_LOSS_PCT = 1.0

    /**
     * In percent. A first change down by this much is no step, as nobody saw the levels in
     * between, and a change up by this much is a charge.
     */
    const val JUMP_PCT = 2.0

    /**
     * How much of the time the first percent took counts, in ms. From a full battery a Karoo 3 took
     * 14 minutes for it. One that saves its battery takes about twice as long.
     */
    const val LONGEST_FIRST_MS = 30 * 60_000L

    /** How long after a step a level above it is no charge yet, in ms of the ride's time. */
    const val SETTLE_MS = 10_000L

    /** How far a clock and the ride's time may run apart within one ride, in ms. */
    const val MEMORY_SLACK_MS = 300_000L

    private val level = StreamInput.of(LEVEL)
    private val time = StreamInput.of(TIME)

    /** The loss in percent per hour, positive while the battery empties. Not rounded. */
    val DRAIN: DerivedCalc = Calc(ValueIds.DOPPIO_DRAIN) { _, lossPerHour, _ -> lossPerHour }

    /**
     * The time until the battery is empty, at the rate of [DRAIN]. It runs down from the last
     * step, and waits where the next one is due: the battery is not below it yet.
     */
    val BATTERY_LEFT: DerivedCalc =
        Calc(ValueIds.DOPPIO_BATTERY_LEFT) { levelPct, lossPerHour, hoursSince ->
            val next = maxOf(levelPct - 1, 0.0)
            val hours = maxOf(levelPct / lossPerHour - hoursSince, next / lossPerHour)
            hours * RawUnits.SECONDS_PER_HOUR
        }

    /**
     * The value [id]. [answer] gets the level in percent, the loss in percent per hour, which is
     * above 0, and the hours since the level last changed. It answers in the base unit of the
     * value.
     */
    private class Calc(
        id: ValueId,
        private val answer: (levelPct: Double, lossPerHour: Double, hoursSince: Double) -> Double,
    ) : DerivedCalc {
        private val unit = RawUnits.of(rowOf(id))
        override val inputs: List<SourceDef.Stream> = listOf(level.stream, time.stream)
        override val keepsMemory: Boolean = true

        override fun memory(i: DerivedInputs): RideMemory? = memoryOf(i)

        /** Goes by the memory of the same inputs, so it does not matter which is asked first. */
        override fun compute(i: DerivedInputs): Reading {
            val ride = memoryOf(i) ?: return NO_NUMBER
            val timeMs = rideTimeMs(i) ?: return NO_NUMBER
            if (level.read(i) == null) return NO_NUMBER
            val stepMs = ride.stepRideMs ?: return NO_NUMBER
            val stepPct = ride.stepPct ?: return NO_NUMBER
            val lossPerHour = lossPerHour(ride, stepPct, stepMs) ?: return NO_NUMBER
            val since = maxOf(hours(stepMs, timeMs), 0.0)
            return Reading.Live(unit.toRaw(answer(stepPct, lossPerHour, since)))
        }
    }

    /** `null` while too little is lost, and while there is no time to divide the loss by. */
    private fun lossPerHour(ride: RideMemory, stepPct: Double, stepMs: Long): Double? {
        val firstPct = ride.firstPct ?: ride.batteryPct
        val firstMs = ride.firstRideMs ?: ride.rideTimeMs
        // The level can drop before the ride's time moves on.
        if (firstPct - stepPct < MIN_LOSS_PCT || stepMs <= firstMs) return null
        val startMs = maxOf(ride.rideTimeMs, firstMs - LONGEST_FIRST_MS)
        return minOf(
            (firstPct - stepPct) / hours(firstMs, stepMs),
            (ride.batteryPct - stepPct) / hours(startMs, stepMs),
        )
    }

    private fun memoryOf(i: DerivedInputs): RideMemory? {
        if (i.ride == RidePhase.IDLE) return null
        val timeMs = rideTimeMs(i)
        val kept = i.memory?.takeUnless { timeMs != null && it.isVoid(timeMs, i) }
        val levelPct = level.read(i)
        if (timeMs == null || levelPct == null) return kept
        val now = RideMemory(levelPct, timeMs, i.nowMs, i.sinceBoot?.boot, i.sinceBoot?.upMs)
        if (kept == null) return now.takeIf { i.ride == RidePhase.RECORDING }
        val lastPct = kept.stepPct ?: kept.batteryPct
        if (levelPct >= lastPct) {
            val up = levelPct - lastPct
            val charged = up >= JUMP_PCT || up > 0 && levelPct >= kept.batteryPct
            val stepMs = kept.stepRideMs
            val isSure = stepMs != null && stepMs - kept.rideTimeMs >= SETTLE_MS
            val settled = !isSure || timeMs - stepMs >= SETTLE_MS
            return if (charged && settled) now else kept
        }
        val stepped = kept.copy(stepPct = levelPct, stepRideMs = timeMs)
        val isFirst = kept.stepPct == null && lastPct - levelPct < JUMP_PCT
        return if (isFirst) stepped.copy(firstPct = levelPct, firstRideMs = timeMs) else stepped
    }

    /**
     * Of another ride. Within one ride its time and a clock move together. The wall clock can be
     * wrong until the first GPS fix sets it, so it counts only over a restart of the device, and
     * there one that is behind says "another ride" too: a memory that is dropped costs a number
     * for a while, one of an earlier ride gives a wrong number.
     */
    private fun RideMemory.isVoid(nowRideTimeMs: Long, i: DerivedInputs): Boolean {
        val rideMs = nowRideTimeMs - rideTimeMs
        if (rideMs < 0) return true
        val now = i.sinceBoot
        if (now != null && upMs != null && boot == now.boot) {
            return now.upMs - upMs - rideMs > MEMORY_SLACK_MS
        }
        return abs(i.nowMs - wallMs - rideMs) > MEMORY_SLACK_MS
    }

    /** In ms whatever the stream's own unit is, as [RideMemory] holds it. */
    private fun rideTimeMs(i: DerivedInputs): Long? =
        time.read(i)?.let { seconds -> (seconds * MS_PER_SECOND).roundToLong() }

    private fun hours(fromMs: Long, toMs: Long): Double = (toMs - fromMs).toDouble() / MS_PER_HOUR

    private const val MS_PER_SECOND = 1_000
    private const val MS_PER_HOUR = MS_PER_SECOND * RawUnits.SECONDS_PER_HOUR
    private val NO_NUMBER = Reading.NoData(Why.NOT_YET)
}

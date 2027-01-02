package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.Why
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * The lowest, the highest and the average air temperature of the ride (KE-240). The Karoo has only
 * the temperature now, so Doppio keeps the three itself ([AirMemory]), over the time the ride is
 * recorded: twice, for a field counts one way or the other (`FieldConfig.trimPeaks`).
 *
 * - [LOWEST], [HIGHEST], [AVERAGE]: every number that was recorded.
 * - [DerivedCalc.trimmed] of each: without the time the Karoo is warm from indoors. It measures the
 *   air with a sensor of its own, inside a case that takes its time: out of a warm home its number
 *   goes on falling for a good while before it is the air's, and so it does after a warm stop.
 *
 * What a trimmed value counts:
 * - riding only: [RIDING_MPS] and more. So a stop nobody paused does not count, nor does a
 *   distance that creeps on while the GPS looks for its place;
 * - and only once the temperature has settled: for [STILL_MS] of riding it stayed within [BAND].
 *   From then on every number counts, so a cold valley or a fast descent does;
 * - a stop of [STOP_MS] or more starts that wait again. What was counted before it stays. Where
 *   the air itself changes fast after such a stop, its degrees are left out until it has settled.
 *   A warm stop that is shorter counts: a wider rule would leave out more of the real ride.
 *   A stop ends with [ROLLING_MS] of riding at a stretch: a GPS that jumps ends none.
 *
 * The time is the ride's total time, which runs through a pause, so a stop can be told by it. A
 * step is [STEP_MS] long: its speed is the distance over that time. Where the distance is not
 * known, the trim counts nothing, and the next step goes by the whole way since.
 *
 * The memory is cleared when the ride is idle, and void when it is of another ride: the ride's time
 * is below the one it holds, or a clock and the ride's time are more than [SLACK_MS] apart since
 * then ([BootTime], as for the battery: the first fix may set the wall clock). The values are
 * worked out side by side from one memory, and one of them can be a moment behind the others. So
 * a time up to [BEHIND_MS] below the memory's is no other ride, and no time is counted before the
 * next step is over: no moment counts twice. Without the trim a new lowest or highest shows at
 * once.
 */
object AirCalcs {
    /** The time between two looks at the ride, in ms. */
    const val STEP_MS = 5_000L

    /** The most that one step counts, in ms: a longer one is a gap of the streams. */
    const val LONGEST_MS = 10_000L

    /** The slowest riding, in m/s: slower is a stop, or a distance that creeps. */
    const val RIDING_MPS = 1.5

    /** The shortest stop after which the temperature must settle again, in ms. */
    const val STOP_MS = 5 * 60_000L

    /** How long a rider must ride at a stretch before a stop is over, in ms. */
    const val ROLLING_MS = 15_000L

    /** How long the temperature must stay within [BAND] before it counts, in ms of riding. */
    const val STILL_MS = 5 * 60_000L

    /** How far apart the numbers of a temperature that has settled can be, in °C. */
    const val BAND = 5.0

    /** How far a clock and the ride's time may run apart within one ride, in ms. */
    const val SLACK_MS = 300_000L

    /** How far one of the values can be behind the others, in ms of the ride's time. */
    const val BEHIND_MS = 10_000L

    private val air = StreamInput.of(ValueIds.TEMPERATURE)
    private val ridden = StreamInput.of(ValueIds.DISTANCE)
    private val time = StreamInput.of(ValueIds.RIDE_TIME)

    val LOWEST: DerivedCalc = calc(ValueIds.DOPPIO_MIN_TEMPERATURE, AirSpan::lowest)
    val HIGHEST: DerivedCalc = calc(ValueIds.DOPPIO_MAX_TEMPERATURE, AirSpan::highest)
    val AVERAGE: DerivedCalc = calc(ValueIds.DOPPIO_AVG_TEMPERATURE, AirSpan::average)

    private fun calc(id: ValueId, answer: (AirSpan) -> Double): DerivedCalc {
        val trimmed = Calc(id, needsDistance = true, AirMemory::trimmed, answer, trimmed = null)
        return Calc(id, needsDistance = false, AirMemory::all, answer, trimmed)
    }

    private class Calc(
        id: ValueId,
        needsDistance: Boolean,
        private val span: (AirMemory) -> AirSpan,
        private val answer: (AirSpan) -> Double,
        override val trimmed: DerivedCalc?,
    ) : DerivedCalc {
        private val unit = RawUnits.of(rowOf(id))
        override val inputs: List<SourceDef.Stream> =
            listOfNotNull(air.stream, ridden.stream.takeIf { needsDistance }, time.stream)

        /** The memory is one, so the distance is read for the trimmed value too. */
        override val alsoReads: List<SourceDef.Stream> =
            listOfNotNull(ridden.stream.takeIf { !needsDistance })
        override val keepsMemory: Boolean = true

        override fun air(i: DerivedInputs): AirMemory? = airOf(i)

        /** Goes by the memory of the same inputs, so it does not matter which is asked first. */
        override fun compute(i: DerivedInputs): Reading =
            airOf(i)?.let(span)?.takeIf { it.countedMs > 0 }
                ?.let { Reading.Live(unit.toRaw(answer(it))) } ?: NO_NUMBER
    }

    private fun airOf(i: DerivedInputs): AirMemory? {
        if (i.ride == RidePhase.IDLE) return null
        val timeMs = time.read(i)?.let { (it * MS_PER_SECOND).roundToLong() }
        val kept = i.air?.takeUnless { timeMs != null && it.isVoid(timeMs, i) }
        val now = air.read(i)
        if (timeMs == null || now == null || i.ride != RidePhase.RECORDING) return kept
        val metres = ridden.read(i)
        if (kept == null) {
            return AirMemory(
                timeMs, i.nowMs, i.sinceBoot?.boot, i.sinceBoot?.upMs,
                metres, timeMs.takeIf { metres != null }, now, now,
            )
        }
        val sinceMs = timeMs - kept.rideTimeMs
        // The trim waits for the step: only then is it known whether the rider rides.
        if (sinceMs < STEP_MS) return kept.copy(all = kept.all.reach(now))
        val here = kept.copy(
            rideTimeMs = timeMs,
            wallMs = i.nowMs,
            boot = i.sinceBoot?.boot,
            upMs = i.sinceBoot?.upMs,
            all = kept.all.with(now, min(sinceMs, LONGEST_MS)),
        )
        return if (metres == null) here else here.moved(now, metres)
    }

    /** The rider has come [metres] far by now: by riding, or at a stop. */
    private fun AirMemory.moved(now: Double, metres: Double): AirMemory {
        val here = copy(distanceM = metres, distanceMs = rideTimeMs)
        if (distanceM == null || distanceMs == null) return here
        val sinceMs = rideTimeMs - distanceMs
        val isRiding = (metres - distanceM) * MS_PER_SECOND >= RIDING_MPS * sinceMs
        val rolledMs = rolledMs + sinceMs
        return when {
            !isRiding -> here.copy(stoodMs = stoodMs + rolledMs, rolledMs = 0)
            stoodMs == 0L -> here.ridden(now, min(sinceMs, LONGEST_MS))
            rolledMs < ROLLING_MS -> here.copy(rolledMs = rolledMs)
            stoodMs < STOP_MS -> here.copy(stoodMs = 0, rolledMs = 0)
            else -> here.copy(low = now, high = now, stillMs = 0, stoodMs = 0, rolledMs = 0)
        }
    }

    /** [now] held for [ms] more of riding: it counts, or the wait goes on. */
    private fun AirMemory.ridden(now: Double, ms: Long): AirMemory {
        if (stillMs >= STILL_MS) return copy(trimmed = trimmed.with(now, ms))
        val low = min(low, now)
        val high = max(high, now)
        if (high - low > BAND) return copy(low = now, high = now, stillMs = 0)
        return copy(low = low, high = high, stillMs = stillMs + ms)
    }

    /** As the battery's: the wall clock counts only over a restart of the device (KE-156). */
    private fun AirMemory.isVoid(nowRideTimeMs: Long, i: DerivedInputs): Boolean {
        val rideMs = nowRideTimeMs - rideTimeMs
        if (rideMs < -BEHIND_MS) return true
        val now = i.sinceBoot
        val sinceMs = if (now != null && upMs != null && boot == now.boot) now.upMs - upMs
        else i.nowMs - wallMs
        return abs(sinceMs - rideMs) > SLACK_MS
    }

    private const val MS_PER_SECOND = 1_000
    private val NO_NUMBER = Reading.NoData(Why.NOT_YET)
}

/** What was counted so far, in °C, over [countedMs]: with 0 of them there is no number. */
data class AirSpan(
    val lowest: Double = 0.0,
    val highest: Double = 0.0,
    val average: Double = 0.0,
    val countedMs: Long = 0,
) {
    /** With [now] counted for [ms] more. */
    fun with(now: Double, ms: Long): AirSpan {
        if (countedMs == 0L) return AirSpan(now, now, now, ms)
        val allMs = countedMs + ms
        return reach(now).copy(
            average = average + (now - average) * ms / allMs,
            countedMs = allMs,
        )
    }

    /** With [now] as a new lowest or highest. Before the first number there is none. */
    fun reach(now: Double): AirSpan =
        if (countedMs == 0L) this else copy(lowest = min(lowest, now), highest = max(highest, now))
}

/**
 * What the air temperatures remember of the ride (KE-240), in °C and ms.
 *
 * [rideTimeMs], [wallMs], [boot] and [upMs]: the ride's total time, the wall clock and the
 * [BootTime] at the end of the last step. [distanceM]: the ride's distance when it was last known,
 * and [distanceMs] the ride's time then. [low] and [high]: what the temperature was between while
 * it settles, and [stillMs] how long that is by now, in riding time. [stoodMs]: how long the
 * rider has stood, 0 on the way, and [rolledMs] how long they ride again since, as long as that
 * does not end the stop. [all] counts every number, [trimmed] those outside the warm time
 * (`AirCalcs`).
 */
data class AirMemory(
    val rideTimeMs: Long,
    val wallMs: Long,
    val boot: Long?,
    val upMs: Long?,
    val distanceM: Double?,
    val distanceMs: Long?,
    val low: Double,
    val high: Double,
    val stillMs: Long = 0,
    val stoodMs: Long = 0,
    val rolledMs: Long = 0,
    val all: AirSpan = AirSpan(),
    val trimmed: AirSpan = AirSpan(),
)

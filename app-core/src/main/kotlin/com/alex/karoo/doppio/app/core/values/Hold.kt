package com.alex.karoo.doppio.app.core.values

/**
 * Turns one stream sample into a [Reading], and keeps the gap after a live value. Pure: the time
 * and the last reading come from the caller, which calls [next] again at [deadline].
 *
 * - A live reading keeps a gap as [Reading.Held] for [holdMs], then it is [Reading.Stopped].
 *   [StreamSample.NotAvailable] is never held: it stops the reading at once.
 * - A kept value (`ValueDef.keepsLast`) is [Reading.Held] with no deadline, whatever ends its
 *   data.
 * - A value that rests at zero (`ValueDef.restsAtZero`) is a live 0 while the Karoo says its stream
 *   is idle. A stream that is lost says nothing about it: that is a gap as any other.
 * - A point can say that there is no number yet ([NONE_YET]). That ends the last one, also a kept
 *   one: on a new lap the lap before is over, and its number says nothing about this one.
 * - "Had a number this ride" lives in the last reading, so it ends when the caller starts again
 *   from `NoData(NOT_YET)`, as it does when the ride goes idle.
 */
class Hold(val holdMs: Long = HOLD_MS) {
    /**
     * The reading after [prev] that [sample] gives at [nowMs]. [key] is the field id to read,
     * [extraKey] that of the total of an n-of-total pair. A point without one of them, or with a
     * number that is not finite, is a point without the key. Without [needsExtra] a point that has
     * no total is a live number alone.
     *
     * A live reading's hold starts at the first sample without a number, since [Reading.Live]
     * carries no time. A later one inside the gap changes what the stream says, not the deadline.
     */
    fun next(
        prev: Reading,
        sample: StreamSample,
        key: String?,
        nowMs: Long,
        extraKey: String? = null,
        keepsLast: Boolean = false,
        restsAtZero: Boolean = false,
        needsExtra: Boolean = true,
    ): Reading {
        if (restsAtZero && sample == StreamSample.Idle) return ZERO
        val now = read(sample, key, extraKey, needsExtra)
        if (now is Reading.Live || saysNoneYet(sample, key)) return now
        val (last, heldUntilMs) = when (prev) {
            is Reading.Live -> prev to null
            is Reading.Held -> prev.last to prev.untilMs
            is Reading.Stopped -> return Reading.Stopped(now)
            Reading.Searching, Reading.NoSensor, is Reading.NoData -> return now
        }
        if (keepsLast) return Reading.Held(last, now, untilMs = null)
        val untilMs = heldUntilMs ?: (nowMs + holdMs)
        return if (now == Reading.NoSensor || nowMs >= untilMs) {
            Reading.Stopped(now)
        } else {
            Reading.Held(last, now, untilMs)
        }
    }

    /** When a live reading's hold ends. `null` for a kept hold. */
    fun deadline(r: Reading): Long? = (r as? Reading.Held)?.untilMs

    companion object {
        /** How long a live reading's blip is held, in ms. This is its one home. */
        const val HOLD_MS = 60_000L

        private val ZERO = Reading.Live(0.0)
    }
}

/** What the stream says now, whatever came before. */
private fun read(
    sample: StreamSample,
    key: String?,
    extraKey: String?,
    needsExtra: Boolean,
): Reading = when (sample) {
    is StreamSample.Streaming -> {
        val value = sample.values.number(key)
        val extra = sample.values.number(extraKey)
        if (value == null || (needsExtra && extraKey != null && extra == null)) {
            Reading.NoData(Why.NO_KEY)
        } else {
            Reading.Live(value, extra)
        }
    }
    StreamSample.Searching -> Reading.Searching
    StreamSample.Idle, StreamSample.Lost -> Reading.NoData(Why.IDLE)
    StreamSample.NotAvailable -> Reading.NoSensor
}

private fun Map<String, Double>.number(key: String?): Double? =
    key?.let(::get)?.takeIf { it.isFinite() && it != NONE_YET }

/** Whether the point itself says that its value has no number yet. */
private fun saysNoneYet(sample: StreamSample, key: String?): Boolean =
    sample is StreamSample.Streaming && key != null && sample.values[key] == NONE_YET

/**
 * What the Karoo sends for a number it does not have yet: the smallest double there is, not 0. Seen
 * with Normalized Power for the first 30 s of a ride and of every lap (KE-235). A real 0 is 0.0.
 */
private const val NONE_YET = Double.MIN_VALUE

package com.alex.karoo.doppio.kit

/**
 * Brings the two numbers of a field into one frame. The Karoo sends an average, or a zone, a few
 * hundredths of a second after the number it belongs to. A frame between the two needs another one
 * after it, and that one holds the next number back.
 *
 * It holds times only, as [SendRhythm] does: the caller tells it each change and does the waiting.
 * Times are in ms, on a clock that never steps back.
 *
 * - While the two are a pair, a number that changed waits for the other one, up to [waitMs].
 * - They are a pair once the second number came within [waitMs] after the main one.
 * - They are none any more when the main number came without it more than [misses] times in a row,
 *   as it does beside a maximum or the average of the last lap. Nor when the second number comes
 *   later than that and within [beatMs] of the main one: it has a beat of its own, as a time has.
 *
 * Not for several threads at once: each field has its own.
 */
class PairRhythm(
    private val waitMs: Long,
    private val misses: Int,
    private val beatMs: Long,
) {
    private var isPair = false

    /** When the main number changed last. `null`: not yet. */
    private var mainAt: Long? = null

    /** How many main numbers in a row came without the second one. */
    private var alone = 0

    /** What changed since the last frame was made, and since when. */
    private var main = false
    private var second = false
    private var since: Long? = null

    /** The [main] number, the [second] one or both changed at [now]. */
    fun changed(now: Long, main: Boolean, second: Boolean) {
        if (!main && !second) return
        if (main) {
            mainAt = now
            if (++alone > misses) isPair = false
        }
        val after = mainAt?.let { now - it }
        if (second && after != null && after < beatMs) {
            isPair = after <= waitMs
            if (isPair) alone = 0
        }
        this.main = this.main || main
        this.second = this.second || second
        since = since ?: now
    }

    /** How long the next frame still waits at [now] for the number that is missing. 0: not. */
    fun wait(now: Long): Long {
        val from = since ?: return 0
        if (!isPair || main == second) return 0
        return (from + waitMs - now).coerceAtLeast(0)
    }

    /**
     * The next frame is made of what came so far. True: a main number is in it, or the second one
     * of a pair, which comes at its moment. Even if nothing of that shows, no main number comes
     * for a beat now: a good time to send what waits ([SendRhythm.next]).
     */
    fun taken(): Boolean {
        val inStep = main || isPair && second
        main = false
        second = false
        since = null
        return inStep
    }
}

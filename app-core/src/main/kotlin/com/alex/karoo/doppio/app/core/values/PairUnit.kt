package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.model.ValueId

/**
 * The unit the two durations of one Blend share (KE-153): `0:48` beside `6:20`. As `48:00` the
 * same 48 minutes would look like the hours next to them.
 *
 * - Hours and minutes for both as soon as one is an hour or more. Minutes and seconds only while
 *   both are under an hour. A lap or an interval timer is no exception: beside a ride of an hour
 *   or more its first minute is `0:00`.
 * - A value in a gap ([Length.Gap]) counts with the last number it had this ride, so a gap in one
 *   stream leaves the other value as it is. One with no number this ride ([Length.None]) does
 *   not count: a new ride forgets the last ride's numbers.
 * - Back to minutes and seconds only when both are under [BACK_UNDER_S]. A time worked out from
 *   the rider's speed swings around the hour, and both values would jump with it.
 *
 * It remembers, so there is one for each field on screen, and one caller at a time. A new one
 * answers for a still picture.
 */
class PairUnit {
    private var pair: Pair<ValueId, ValueId>? = null
    private var main: Double? = null
    private var second: Double? = null
    private var hours = false

    /**
     * Whether both values of [pair], the main and the second value, show hours and minutes now.
     * Another pair starts anew.
     */
    fun inHours(pair: Pair<ValueId, ValueId>, main: Length, second: Length): Boolean {
        if (pair != this.pair) {
            this.pair = pair
            this.main = null
            this.second = null
            hours = false
        }
        this.main = main.seconds(this.main)
        this.second = second.seconds(this.second)
        val from = if (hours) BACK_UNDER_S else HOUR_S
        hours = listOfNotNull(this.main, this.second).any { Formatter.wholeSeconds(it) >= from }
        return hours
    }

    /** What one value of the pair says of its length now. */
    sealed interface Length {
        /** Its number, in seconds. */
        data class Of(val seconds: Double) : Length

        /** No number now, one before it this ride: the last one counts. */
        data object Gap : Length

        /** No number this ride. */
        data object None : Length

        /** The seconds that count, [last] being the ones that counted before. */
        fun seconds(last: Double?): Double? = when (this) {
            is Of -> seconds
            Gap -> last
            None -> null
        }
    }

    companion object {
        private const val HOUR_S = 3_600L

        /** 58 minutes: a pair in hours stays in hours down to `0:58`. */
        const val BACK_UNDER_S = 3_480L
    }
}

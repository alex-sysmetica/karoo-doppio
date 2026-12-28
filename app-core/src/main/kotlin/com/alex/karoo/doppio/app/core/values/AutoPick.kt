package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.AutoRule
import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.format.RawUnits

/**
 * Which of its two values an auto-switch value shows now (KE-184), by [rule]. Pure: the numbers
 * come from the caller. It remembers what it showed ([keep]), so there is one for each auto-switch
 * value, and one caller at a time. Not for [AutoRule.POI_FIRST], which asks no numbers: that is
 * [NextStop].
 *
 * With no number on either side the last side stays, and before any number it is the first one.
 * With a number on one side only, that side shows, and it is not remembered: the other one may
 * be about to come.
 */
class AutoPick(private val rule: AutoRule) {
    init {
        require(rule != AutoRule.POI_FIRST) { "NextStop picks the side of $rule" }
    }

    /** The side the rule chose from two numbers. */
    private var side: Side? = null
    private var first = 0.0
    private var second = 0.0

    /**
     * The side to show for the two numbers, `null` for a side without one: seconds until the
     * event for [AutoRule.NEXT_EVENT], metres left to climb and to descend for
     * [AutoRule.CLIMB_FIRST]. Asking changes nothing: [keep] does.
     */
    fun side(first: Double?, second: Double?): Side = when {
        first == null && second == null -> side ?: Side.FIRST
        first == null -> Side.SECOND
        second == null -> Side.FIRST
        rule == AutoRule.NEXT_EVENT -> nextEvent(first, second)
        else -> climbFirst(up = first, down = second)
    }

    /** The side for these numbers shows: the next choice is made from it. */
    fun keep(first: Double?, second: Double?) {
        if (first == null || second == null) return
        side = side(first, second)
        this.first = first
        this.second = second
    }

    /**
     * Whether the two numbers are chosen as at a start: nothing is kept yet, or they are of
     * another way than the kept ones. They come one after the other, so the first of them stands
     * beside an old one: the caller waits for both before it shows or keeps them.
     */
    fun startsAnew(first: Double?, second: Double?): Boolean =
        first != null && second != null &&
            (side == null || rule == AutoRule.CLIMB_FIRST && isAnotherWay(first, second))

    /** Starts again, as if nothing had shown: another ride. */
    fun forget() {
        side = null
    }

    /** The event that comes first. One that is over comes again about a day later. */
    private fun nextEvent(first: Double, second: Double): Side =
        if (untilNext(second) < untilNext(first)) Side.SECOND else Side.FIRST

    /**
     * The climb, until what is left is a descent: at least [COUNTS_M] down, and [TO_DESCENT]
     * times what is left up. A metre up is about that much work beside a metre down.
     *
     * Back to the climb takes less, so a small rise on the way down does not switch it to and
     * fro: at least [COUNTS_M] up with under [TO_CLIMB] times as much down, or simply
     * [LAST_RISE_M] more up than down, the last rise after the valley.
     *
     * On another way ([isAnotherWay]) the choice is made as at a start.
     */
    private fun climbFirst(up: Double, down: Double): Side {
        val descent = down >= COUNTS_M && down >= TO_DESCENT * up
        val stays = side == Side.SECOND && !isAnotherWay(up, down) &&
            up < down + LAST_RISE_M && (up < COUNTS_M || down >= TO_CLIMB * up)
        return if (descent || stays) Side.SECOND else Side.FIRST
    }

    /**
     * Along one way both numbers only get smaller. One that grows by [COUNTS_M] at once is of
     * another route or the next POI.
     */
    private fun isAnotherWay(up: Double, down: Double): Boolean =
        up - first >= COUNTS_M || down - second >= COUNTS_M

    enum class Side { FIRST, SECOND }

    companion object {
        /** From this much on, a rise or a drop is worth the field. */
        const val COUNTS_M = 30.0

        /** So many times the way up must be left down for the descent to show. */
        const val TO_DESCENT = 10

        /** Under so many times, the climb is back. */
        const val TO_CLIMB = 7

        /** So much more up than down brings the climb back, however little it is. */
        const val LAST_RISE_M = 15.0

        /**
         * The number [AutoPick] reads for [def]: a clock value as the seconds from [nowMs] to it,
         * any other in its base unit. A kept value counts with its last number. `null` for a
         * reading without one.
         */
        fun number(def: ValueDef, reading: Reading, nowMs: Long): Double? {
            val live = when (reading) {
                is Reading.Live -> reading
                is Reading.Held -> reading.last
                is Reading.Stopped, Reading.Searching, Reading.NoSensor, is Reading.NoData -> null
            }
            val base = live?.value?.takeIf { it.isFinite() }?.let(RawUnits.of(def)::toBase)
                ?: return null
            return if (def.format == FormatId.CLOCK) base - nowMs / MS_PER_S else base
        }

        /** The seconds until an event of the sun comes, or comes again: always above 0. */
        fun untilNext(seconds: Double): Double =
            if (seconds > 0) seconds else DAY_S - (-seconds).mod(DAY_S)

        /**
         * [reading] of the sun event [def], as [untilNext] counts it: one that is over by its own
         * [number] is the same event of the next day, so a time to it is never below 0.
         */
        fun coming(def: ValueDef, reading: Reading, number: Double): Reading {
            if (number > 0) return reading
            val more = RawUnits.of(def).toRaw(untilNext(number) - number)
            fun Reading.Live.moved() = copy(value = value + more)
            return when (reading) {
                is Reading.Live -> reading.moved()
                is Reading.Held -> reading.copy(last = reading.last.moved())
                is Reading.Stopped, Reading.Searching, Reading.NoSensor, is Reading.NoData ->
                    reading
            }
        }

        private const val MS_PER_S = 1_000.0
        private const val DAY_S = RawUnits.SECONDS_PER_DAY.toDouble()
    }
}

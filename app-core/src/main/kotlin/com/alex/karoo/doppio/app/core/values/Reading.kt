package com.alex.karoo.doppio.app.core.values

/**
 * The state of one value at one moment.
 *
 * "Had a number this ride" is in the reading: [Held] and [Stopped] had one. A reading without a
 * number that is neither never had one this ride.
 */
sealed interface Reading {
    /**
     * The raw number as the stream gives it, or the 0 of a value that rests at zero
     * (`ValueDef.restsAtZero`) while its stream is idle. [extra] is the total of an n-of-total
     * pair, `null` where the stream gave none and the value does not need it.
     */
    data class Live(val value: Double, val extra: Double? = null) : Reading

    /**
     * [now] is what the stream says, [last] the value before it. A live reading's blip has a
     * deadline [untilMs]; `null` means the value keeps its last number for the ride.
     */
    data class Held(val last: Live, val now: Reading, val untilMs: Long?) : Reading

    data object Searching : Reading

    data object NoSensor : Reading

    data class NoData(val why: Why) : Reading

    /** Had a number this ride and has none now: a live reading after its hold. */
    data class Stopped(val now: Reading) : Reading
}

/** The reason inside [Reading.NoData]. */
enum class Why {
    NO_ROUTE,
    NO_POI_AHEAD,
    OFF_CLIMB,
    NO_LAP_YET,
    NOT_YET,
    NO_WORKOUT,
    IDLE,
    NO_KEY,
    NO_PROFILE,
}

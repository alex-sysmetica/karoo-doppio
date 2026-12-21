package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.model.Slot

/**
 * The ride path's log and counters. Callable from any thread.
 *
 * No secret, no position, no serial number in a message: riders attach the file to a report.
 */
interface RideLog {
    fun i(msg: String)

    fun w(msg: String)

    fun e(msg: String, t: Throwable? = null)

    /** Counts one [c] for [slot]; `null` for a count that belongs to no slot. */
    fun count(slot: Slot?, c: Counter)
}

/** What [RideLog.count] counts, per slot. */
enum class Counter { FRAME, SEND_FAILED, SAFE_PLAN, BLANK, RESUBSCRIBE, CELL_APPROX, TOO_SOON }

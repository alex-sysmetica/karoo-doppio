package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.model.FieldPlace

/**
 * The ride path's log and counters. Callable from any thread.
 *
 * No secret, no position, no serial number in a message: riders attach the file to a report.
 *
 * [i], [w] and [e] are always written. [d] is the detail of the debug log, written only while the
 * rider records one (`AppSettings.debugLogs`), and only there.
 */
interface RideLog {
    fun i(msg: String)

    fun w(msg: String)

    fun e(msg: String, t: Throwable? = null)

    /**
     * One line of detail, `<area>.<what> key=value …`. [msg] runs only while [recording] is not
     * 0. A call never throws, whatever [msg] does, and never waits: a field's frame, a call the
     * Karoo waits for and the main thread all make it.
     *
     * A line may hold the numbers a field shows, but not the ones that say where a ride was or
     * what the rider weighs and can do ([SessionTrace.PRIVATE]).
     */
    fun d(msg: () -> String) = Unit

    /**
     * 0 while no debug log is recorded, else the number of the recording: who writes only changes
     * begins again when it differs, so each recording holds the whole state.
     */
    val recording: Int get() = 0

    /** Counts one [c] for the field [slot]; `null` for a count that belongs to no field. */
    fun count(slot: FieldPlace?, c: Counter)
}

/**
 * What [RideLog.count] counts, per field. [FRAME] leaves out the frames of one with a private
 * value ([SessionTrace.hides]).
 */
enum class Counter { FRAME, SEND_FAILED, SAFE_PLAN, BLANK, RESUBSCRIBE, CELL_APPROX, TOO_SOON }

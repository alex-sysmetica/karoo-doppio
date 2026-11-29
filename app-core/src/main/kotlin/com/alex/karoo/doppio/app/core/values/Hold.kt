// STUB: owned by C3
package com.alex.karoo.doppio.app.core.values

/** Turns one stream sample into a [Reading], and keeps the gap after a live value. Pure. */
class Hold(val holdMs: Long = HOLD_MS) {
    fun next(
        prev: Reading,
        sample: StreamSample,
        key: String?,
        nowMs: Long,
        extraKey: String? = null,
        keepsLast: Boolean = false,
    ): Reading = TODO()

    /** When a live reading's hold ends. `null` for a kept hold. */
    fun deadline(r: Reading): Long? = TODO()

    companion object {
        /** How long a live reading's blip is held, in ms. This is its one home. */
        const val HOLD_MS = 60_000L
    }
}

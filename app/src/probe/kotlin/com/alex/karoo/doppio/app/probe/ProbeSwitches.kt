package com.alex.karoo.doppio.app.probe

import android.content.Context
import android.content.SharedPreferences

/**
 * The probe's switches, set in [ProbeActivity] and read by the tiles at each tick. They live in
 * the probe's own preferences file `probe`.
 *
 * - [frameMode]: off, a tile sends one still frame; on, a new frame every [FRAME_MS] (S5, S7).
 * - [filled]: every tile paints a filled background instead of a transparent one (S3).
 * - [holdKeys]: the activity keeps every key after logging it, so BACK does not close it (S9).
 */
object ProbeSwitches {
    /** The time between two frames in frame mode. The Karoo drops an update sooner than 900 ms. */
    const val FRAME_MS = 920L

    /** The header band of every frame, for `FieldSplit.views`. */
    const val HEADER_PX = 40

    private const val FILE = "probe"
    private const val FRAME_MODE = "frame_mode"
    private const val FILLED = "filled"
    private const val HOLD_KEYS = "hold_keys"

    fun frameMode(context: Context): Boolean = prefs(context).getBoolean(FRAME_MODE, false)

    fun filled(context: Context): Boolean = prefs(context).getBoolean(FILLED, false)

    fun holdKeys(context: Context): Boolean = prefs(context).getBoolean(HOLD_KEYS, false)

    fun setFrameMode(context: Context, on: Boolean) = set(context, FRAME_MODE, on)

    fun setFilled(context: Context, on: Boolean) = set(context, FILLED, on)

    fun setHoldKeys(context: Context, on: Boolean) = set(context, HOLD_KEYS, on)

    private fun set(context: Context, key: String, on: Boolean) {
        prefs(context).edit().putBoolean(key, on).apply()
        ProbeLog.i("act", "switch $key=$on")
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}

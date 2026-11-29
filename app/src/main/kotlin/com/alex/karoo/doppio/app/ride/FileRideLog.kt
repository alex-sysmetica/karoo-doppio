// STUB: owned by R3
package com.alex.karoo.doppio.app.ride

import android.content.Context
import com.alex.karoo.doppio.app.core.model.Slot

/**
 * The ride log over the ride kit's file tree, in every build type.
 *
 * The stub is a no-op: it plants no tree, writes no line and keeps no count, so the graph can
 * build it from day one.
 */
@Suppress("UNUSED_PARAMETER")
class FileRideLog(context: Context) : RideLog {
    override fun i(msg: String) = Unit

    override fun w(msg: String) = Unit

    override fun e(msg: String, t: Throwable?) = Unit

    override fun count(slot: Slot?, c: Counter) = Unit
}

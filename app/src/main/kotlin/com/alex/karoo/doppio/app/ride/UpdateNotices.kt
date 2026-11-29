// STUB: owned by R4
package com.alex.karoo.doppio.app.ride

import android.content.Context
import com.alex.karoo.doppio.app.AppGraph
import io.hammerhead.karooext.KarooSystemService
import kotlinx.coroutines.CoroutineScope

/**
 * The update notices on the Karoo, over the ride kit's update check. Started when the extension
 * service starts, stopped when it stops.
 *
 * The stub does nothing: [start] and [stop] are empty, so the service can call them from day
 * one.
 */
@Suppress("UNUSED_PARAMETER")
class UpdateNotices(context: Context, service: KarooSystemService, graph: AppGraph) {
    fun start(scope: CoroutineScope) = Unit

    fun stop() = Unit
}

// STUB: owned by C1
package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.store.KeyValue
import com.alex.karoo.doppio.app.core.values.derived.RideMemory
import kotlinx.coroutines.flow.StateFlow

/**
 * The store of the runtime records: the ride memory. It loads on first read, one writer at a
 * time. [ride] is `null` when there is no readable memory.
 */
@Suppress("UNUSED_PARAMETER")
class RuntimeStore(kv: KeyValue) {
    val ride: StateFlow<RideMemory?> get() = TODO()

    /** `null` removes the memory. */
    fun setRide(memory: RideMemory?): Unit = TODO()
}

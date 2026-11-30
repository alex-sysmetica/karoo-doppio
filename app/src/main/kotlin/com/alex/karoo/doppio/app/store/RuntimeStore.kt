package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.store.KeyValue
import com.alex.karoo.doppio.app.core.store.SettingsCodec
import com.alex.karoo.doppio.app.core.values.derived.RideMemory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import timber.log.Timber

/**
 * The store of the runtime records: the ride memory. It loads on first read, one writer at a
 * time. [ride] is `null` when there is no readable memory: an unreadable one is logged, never
 * copied aside, and the next memory replaces it.
 */
class RuntimeStore(private val kv: KeyValue) {
    private val held by lazy(this) { firstRead() }

    val ride: StateFlow<RideMemory?> get() = held.flow

    /** Memory first, then the file. `null` removes the memory. */
    @Synchronized
    fun setRide(memory: RideMemory?) {
        val held = held
        held.raw = memory?.let { SettingsCodec.mergeRide(held.raw, held.ride.value, it) }
        held.ride.value = memory
        // The latest text: a collector that runs in place may have set another memory since.
        kv.write(mapOf(SettingsCodec.RIDE_KEY to held.raw?.toString()))
    }

    private fun firstRead(): Held {
        val loaded = SettingsCodec.readRide(kv)
        if (loaded.corrupt) Timber.w("store.bad key=%s", SettingsCodec.RIDE_KEY)
        return Held(loaded.ride, loaded.raw)
    }

    /** The memory and the raw object behind it: swapped together, under the lock. */
    private class Held(first: RideMemory?, var raw: JsonObject?) {
        val ride = MutableStateFlow(first)
        val flow: StateFlow<RideMemory?> = ride.asStateFlow()
    }
}

package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.store.KeyValue
import com.alex.karoo.doppio.app.core.store.SettingsCodec
import com.alex.karoo.doppio.app.core.sun.LastPlace
import com.alex.karoo.doppio.app.core.values.derived.AirMemory
import com.alex.karoo.doppio.app.core.values.derived.AirSpan
import com.alex.karoo.doppio.app.core.values.derived.ClimbStart
import com.alex.karoo.doppio.app.core.values.derived.RideMemory
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import timber.log.Timber

/**
 * The store of the runtime records: the ride memory, the start of the climb, the air temperatures
 * of the ride, the last place and whether the rider said no to a capture of the screen. Each loads
 * on first read, one writer at a time. [ride] is `null` when there is no readable memory: an
 * unreadable one is logged, never copied aside, and the next memory replaces it.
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

    private val climbState by lazy(this) { MutableStateFlow(SettingsCodec.readClimb(kv)) }

    /** Where the climb began that the rider is on, or was on last (KE-233). */
    val climb: ClimbStart? get() = climbState.value

    /** Memory first, then the file. `null` removes it. The same start again writes nothing. */
    @Synchronized
    fun setClimb(climb: ClimbStart?) {
        if (climbState.value == climb) return
        climbState.value = climb
        kv.write(mapOf(SettingsCodec.CLIMB_KEY to climb?.let(SettingsCodec::climbText)))
    }

    private val airState by lazy(this) { MutableStateFlow(SettingsCodec.readAir(kv)) }

    /** What the file holds of [air], `null` also when that is not known. */
    private var storedAir: AirMemory? = null

    /** What is known of the ride's air temperatures (KE-240). */
    val air: AirMemory? get() = airState.value

    /**
     * Memory first, then the file. `null` removes it. The memory changes every few seconds of a
     * ride, the file when a restart would tell: with the first number, a new lowest or highest,
     * a wait that starts again, and else once in [AIR_WRITE_MS].
     */
    @Synchronized
    fun setAir(air: AirMemory?) {
        if (airState.value == air) return
        airState.value = air
        val stored = storedAir
        if (air != null && stored != null && !air.tellsMoreThan(stored)) return
        storedAir = air
        kv.write(mapOf(SettingsCodec.AIR_KEY to air?.let(SettingsCodec::airText)))
    }

    private fun AirMemory.tellsMoreThan(stored: AirMemory): Boolean =
        all.tellsMoreThan(stored.all) || trimmed.tellsMoreThan(stored.trimmed) ||
            stillMs < stored.stillMs || abs(wallMs - stored.wallMs) >= AIR_WRITE_MS

    private fun AirSpan.tellsMoreThan(stored: AirSpan): Boolean =
        lowest != stored.lowest || highest != stored.highest ||
            (countedMs > 0) != (stored.countedMs > 0)

    private val placeState by lazy(this) { MutableStateFlow(SettingsCodec.readPlace(kv)) }

    /** Where a ride was last, for Doppio's own sunset (KE-176); `null`: not known. */
    val place: LastPlace? get() = placeState.value

    /** Memory first, then the file. The same place again writes nothing. */
    @Synchronized
    fun setPlace(place: LastPlace) {
        if (placeState.value == place) return
        placeState.value = place
        kv.write(mapOf(SettingsCodec.PLACE_KEY to SettingsCodec.placeText(place)))
    }

    private val declinedState by lazy(this) {
        MutableStateFlow(kv.int(SettingsCodec.DECLINED_KEY) == DECLINED)
    }

    /** The rider's last answer to a capture of the screen is no (KE-216). */
    val captureDeclined: StateFlow<Boolean> get() = declinedState

    /** Memory first, then the file. The same answer again writes nothing. */
    @Synchronized
    fun setCaptureDeclined(declined: Boolean) {
        if (declinedState.value == declined) return
        declinedState.value = declined
        kv.write(mapOf(SettingsCodec.DECLINED_KEY to DECLINED.takeIf { declined }))
    }

    private fun firstRead(): Held {
        val loaded = SettingsCodec.readRide(kv)
        if (loaded.corrupt) Timber.w("store.bad key=%s", SettingsCodec.RIDE_KEY)
        return Held(loaded.ride, loaded.raw)
    }

    private companion object {
        /** What is stored for a no; nothing is for a yes, or before the first question. */
        const val DECLINED = 1

        /** How old the stored air temperatures may be, in ms. */
        const val AIR_WRITE_MS = 60_000L
    }

    /** The memory and the raw object behind it: swapped together, under the lock. */
    private class Held(first: RideMemory?, var raw: JsonObject?) {
        val ride = MutableStateFlow(first)
        val flow: StateFlow<RideMemory?> = ride.asStateFlow()
    }
}

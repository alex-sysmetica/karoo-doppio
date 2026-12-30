package com.alex.karoo.doppio.app.karoo

import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample

/**
 * The only seam over the Karoo's system service for data. Only the link calls it.
 *
 * Callbacks run on a binder thread, and the Karoo waits until they return: a callback only
 * hands the value over. `onEnd(msg)` reports the service's error, `onEnd(null)` its completion;
 * after either the consumer is gone and stays silent until it is added again. A consumer whose
 * add throws is not there. [disconnect] removes every consumer and reports none.
 */
interface KarooPort {
    /**
     * [onState] says `true` when the Karoo's service is there and `false` when it went away.
     * Meanwhile no consumer hears anything, not even an end. Each one stays, and hears again by
     * itself once the service is back.
     */
    fun connect(onState: (Boolean) -> Unit)

    fun disconnect()

    /**
     * Adds a consumer of the stream [typeId], a type id string of the Karoo. Returns its
     * consumer id. Samples are read by key.
     */
    fun stream(
        typeId: String,
        onSample: (StreamSample) -> Unit,
        onEnd: (String?) -> Unit,
    ): String

    /** Adds a consumer of the events of [kind]. Returns its consumer id. */
    fun events(kind: EventKind, onEvent: (PortEvent) -> Unit, onEnd: (String?) -> Unit): String

    fun remove(consumerId: String)
}

/**
 * The six kinds of event the port listens to: one [KarooPort.events] call per kind. [PROFILE] is
 * the rider's, [PAGE] the ride page on screen, [PAGES] all pages of the ride profile.
 */
enum class EventKind { RIDE, PROFILE, NAV, PAGE, PAGES, LAP }

/** One event of the port, as a plain type of `:app-core`: never a type of the Karoo's SDK. */
sealed interface PortEvent {
    data class Ride(val phase: RidePhase) : PortEvent

    data class Profile(val p: ProfileSnapshot) : PortEvent

    data class Nav(val n: NavSnapshot) : PortEvent

    data class Page(val p: PageSnapshot) : PortEvent

    data class Pages(val pages: ToldPages) : PortEvent

    /** A lap began. */
    data object Lap : PortEvent
}

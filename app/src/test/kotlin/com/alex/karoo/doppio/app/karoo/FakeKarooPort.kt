package com.alex.karoo.doppio.app.karoo

import com.alex.karoo.doppio.app.core.values.StreamSample

/**
 * A [KarooPort] for tests: it keeps every consumer as the Karoo would, and the test plays the
 * Karoo. Each callback runs on the caller's thread, as a binder thread would call it.
 *
 * - [calls] lists every call in order: `connect`, `disconnect`, `stream <typeId>`,
 *   `events <KIND>`, `remove <typeId or KIND>`.
 * - [sample] and [event] reach every consumer of a type or kind. [end] and [endEvents] end them
 *   as the Karoo does after an error or a completion: the consumer is gone, then `onEnd` runs.
 * - [service] says that the Karoo's service went away or is back. Every consumer stays: the SDK
 *   registers them again by itself.
 * - [disconnect] drops every consumer and tells none, as the Karoo does. [onDisconnect] runs
 *   first, while the consumers are still there.
 * - [failNextAdd] and [failDisconnect] make a call throw, as the Karoo's service does when it
 *   has just died.
 */
class FakeKarooPort : KarooPort {
    private val log = mutableListOf<String>()
    private val streams = LinkedHashMap<String, StreamConsumer>()
    private val listeners = LinkedHashMap<String, EventConsumer>()
    private var next = 0
    private var onState: ((Boolean) -> Unit)? = null

    /** Every call so far, the oldest first. */
    val calls: List<String> @Synchronized get() = log.toList()

    /** Connected and not disconnected since. */
    @get:Synchronized
    var connected = false
        private set

    /** Runs inside [disconnect], before the consumers are dropped. */
    @Volatile
    var onDisconnect: () -> Unit = {}

    /** The next [stream] or [events] call throws this, after it is listed in [calls]. */
    @Volatile
    var failNextAdd: Exception? = null

    /** [disconnect] throws this, after it dropped every consumer. */
    @Volatile
    var failDisconnect: Exception? = null

    @Synchronized
    override fun connect(onState: (Boolean) -> Unit) {
        log += "connect"
        connected = true
        this.onState = onState
    }

    override fun disconnect() {
        synchronized(this) { log += "disconnect" }
        onDisconnect()
        synchronized(this) {
            streams.clear()
            listeners.clear()
            connected = false
            onState = null
        }
        failDisconnect?.let { throw it }
    }

    @Synchronized
    override fun stream(
        typeId: String,
        onSample: (StreamSample) -> Unit,
        onEnd: (String?) -> Unit,
    ): String {
        log += "stream $typeId"
        failed()
        val id = "consumer-${++next}"
        streams[id] = StreamConsumer(typeId, onSample, onEnd)
        return id
    }

    @Synchronized
    override fun events(
        kind: EventKind,
        onEvent: (PortEvent) -> Unit,
        onEnd: (String?) -> Unit,
    ): String {
        log += "events $kind"
        failed()
        val id = "consumer-${++next}"
        listeners[id] = EventConsumer(kind, onEvent, onEnd)
        return id
    }

    @Synchronized
    override fun remove(consumerId: String) {
        val name = streams.remove(consumerId)?.typeId ?: listeners.remove(consumerId)?.kind?.name
        log += "remove ${name ?: consumerId}"
    }

    fun service(up: Boolean) {
        synchronized(this) { onState }?.invoke(up)
    }

    /** The live consumers of the stream [typeId]. */
    @Synchronized
    fun consumers(typeId: String): Int = streams.values.count { it.typeId == typeId }

    /** The live consumers of the events of [kind]. */
    @Synchronized
    fun consumers(kind: EventKind): Int = listeners.values.count { it.kind == kind }

    /** How often [call] was made. */
    @Synchronized
    fun count(call: String): Int = log.count { it == call }

    fun sample(typeId: String, sample: StreamSample) {
        val to = synchronized(this) { streams.values.filter { it.typeId == typeId } }
        to.forEach { it.onSample(sample) }
    }

    fun end(typeId: String, msg: String? = null) {
        val ended = synchronized(this) {
            streams.entries.filter { it.value.typeId == typeId }.map { (id, consumer) ->
                streams.remove(id)
                consumer
            }
        }
        ended.forEach { it.onEnd(msg) }
    }

    fun event(kind: EventKind, event: PortEvent) {
        val to = synchronized(this) { listeners.values.filter { it.kind == kind } }
        to.forEach { it.onEvent(event) }
    }

    /** [thenCompletes]: the Karoo reports the error [msg] and then a completion too. */
    fun endEvents(kind: EventKind, msg: String? = null, thenCompletes: Boolean = false) {
        val ended = synchronized(this) {
            listeners.entries.filter { it.value.kind == kind }.map { (id, consumer) ->
                listeners.remove(id)
                consumer
            }
        }
        ended.forEach {
            it.onEnd(msg)
            if (thenCompletes) it.onEnd(null)
        }
    }

    private fun failed() {
        val failure = failNextAdd ?: return
        failNextAdd = null
        throw failure
    }

    private class StreamConsumer(
        val typeId: String,
        val onSample: (StreamSample) -> Unit,
        val onEnd: (String?) -> Unit,
    )

    private class EventConsumer(
        val kind: EventKind,
        val onEvent: (PortEvent) -> Unit,
        val onEnd: (String?) -> Unit,
    )
}

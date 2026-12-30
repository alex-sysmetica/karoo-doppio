package com.alex.karoo.doppio.app.karoo

import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.ride.Counter
import com.alex.karoo.doppio.app.ride.RideLog
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The one connection to the Karoo, over [port], with a reference count. Built once, by the
 * graph.
 *
 * - The first [acquire] connects and starts the connection's scope; every consumer is added
 *   inside it. The last [release] ends that scope, sets [profile], [page] and [pages] to `null`,
 *   then disconnects, in this order: the Karoo drops every consumer at a disconnect and says
 *   nothing, so nothing may wait on one after it.
 * - A [release] without a matching [acquire] does nothing. A later [acquire] adds everything
 *   again, also under the collectors of [stream] that outlived the connection.
 * - The events of the six kinds become [ride], [profile], [nav], [page], [pages] and [lapAt]. Their
 *   consumers, like the streams', are added again on the [Resubscribe] schedule after an end.
 * - When the Karoo's service goes away under the connection, every open stream says
 *   [StreamSample.Lost], and the states of the events keep what they were told. Nothing is added
 *   again here: the port's consumers go on by themselves once the service is back.
 * - While no connection is up, [stream] emits [StreamSample.Lost] once: a stream that the link
 *   dropped has ended. Before the first [acquire] it emits nothing.
 *
 * [scope] is the process's: the connection's scope is its child. [log] counts every subscribe
 * after an end, and its detail has every end. It does not say what the streams of the
 * types in [untold] send, as long as they send no other keys than the ones given there. [now] is a
 * clock that never steps back.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LiveKarooLink(
    private val port: KarooPort,
    private val scope: CoroutineScope,
    private val log: RideLog,
    private val untold: Map<String, Set<String>>,
    private val now: () -> Long,
) : KarooLink {
    /** Held while the count changes and while a consumer is added. */
    private val lock = Any()
    private var users = 0
    private var linkScope: CoroutineScope? = null
    private val hub = MutableStateFlow<Hub>(Hub.Never)

    private val profileState = MutableStateFlow<ProfileSnapshot?>(null)
    private val rideState = MutableStateFlow(RidePhase.IDLE)
    private val navState = MutableStateFlow(NavSnapshot(NavKind.IDLE, null, false, emptyList()))
    private val pageState = MutableStateFlow<PageSnapshot?>(null)
    private val lapState = MutableStateFlow<Long?>(null)
    private val pagesState = MutableStateFlow<ToldPages?>(null)

    override val profile: StateFlow<ProfileSnapshot?> = profileState.asStateFlow()
    override val ride: StateFlow<RidePhase> = rideState.asStateFlow()
    override val nav: StateFlow<NavSnapshot> = navState.asStateFlow()
    override val page: StateFlow<PageSnapshot?> = pageState.asStateFlow()
    override val lapAt: StateFlow<Long?> = lapState.asStateFlow()
    override val pages: StateFlow<ToldPages?> = pagesState.asStateFlow()

    @Volatile override var pageToldAt: Long? = null
        private set

    override fun acquire() {
        synchronized(lock) {
            users += 1
            log.d { "link.acquire users=$users" }
            if (users > 1) return
            log.guard("link.connect") {
                port.connect { up ->
                    log.d { "link.connected $up" }
                    if (!up) (hub.value as? Hub.Up)?.streams?.lost()
                }
            }
            val connection = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.job()))
            linkScope = connection
            EventKind.entries.forEach { listen(connection, it, ends = 0) }
            hub.value = Hub.Up(StreamHub(port, connection, log, lock, untold))
        }
    }

    override fun release() {
        synchronized(lock) {
            if (users == 0) return
            users -= 1
            log.d { "link.release users=$users" }
            if (users > 0) return
            linkScope?.cancel()
            linkScope = null
            hub.value = Hub.Down
            profileState.value = null
            pageState.value = null
            pagesState.value = null
            pageToldAt = null
            lapState.value = null
            log.guard("link.disconnect") { port.disconnect() }
        }
    }

    override fun stream(typeId: String): Flow<StreamSample> =
        hub.flatMapLatest { it.stream(typeId) }

    /**
     * Adds the consumer of [kind]'s events inside [connection], and adds it again after an end.
     * [ends]: the ends in a row before this subscribe.
     */
    private fun listen(connection: CoroutineScope, kind: EventKind, ends: Int) {
        val calm = connection.launch { delay(Resubscribe.CALM_MS) }
        // The Karoo can report an error and then a completion of one consumer: one end.
        val ended = AtomicBoolean(false)
        fun again(msg: String?) {
            if (!ended.compareAndSet(false, true)) return
            // A consumer that lived through the longest wait starts the schedule again.
            val next = if (calm.isCompleted && !calm.isCancelled) 0 else ends
            // The length alone: the Karoo's word on a profile or a route could quote it.
            log.d {
                "events.end $kind msgLength=${msg?.length} again=${Resubscribe.waitMs(next)}"
            }
            calm.cancel()
            connection.launch {
                delay(Resubscribe.waitMs(next))
                log.count(null, Counter.RESUBSCRIBE)
                listen(connection, kind, next + 1)
            }
        }
        synchronized(lock) {
            if (!connection.isActive) return
            val added = log.guard("events.add kind=$kind") {
                port.events(kind, onEvent = { take(connection, it) }, onEnd = { again(it) })
            }
            // A consumer that cannot be added counts as one that ended at once.
            if (added == null) again(null) else log.d { "events.add $kind try=${ends + 1}" }
        }
    }

    /**
     * Sets the state of [event] while [connection] is up. A binder thread calls it, so it takes
     * no lock: a value set while the connection ends is taken back.
     */
    private fun take(connection: CoroutineScope, event: PortEvent) {
        if (!connection.isActive) return
        when (event) {
            is PortEvent.Ride -> rideState.value = event.phase
            is PortEvent.Lap -> lapState.value = now()
            is PortEvent.Nav -> navState.value = event.n.after(navState.value)
            is PortEvent.Profile -> {
                profileState.value = event.p
                if (!connection.isActive) profileState.compareAndSet(event.p, null)
            }
            is PortEvent.Page -> {
                pageToldAt = now()
                pageState.value = event.p
                if (!connection.isActive) pageState.compareAndSet(event.p, null)
            }
            is PortEvent.Pages -> {
                pagesState.value = event.pages
                if (!connection.isActive) pagesState.compareAndSet(event.pages, null)
            }
        }
    }

    /** The streams of the connection, or what a collector sees without one. */
    private sealed interface Hub {
        fun stream(typeId: String): Flow<StreamSample>

        /** No connection yet: nothing has been said. */
        data object Never : Hub {
            override fun stream(typeId: String): Flow<StreamSample> = emptyFlow()
        }

        /** The connection was dropped: every stream has ended. */
        data object Down : Hub {
            override fun stream(typeId: String): Flow<StreamSample> = flowOf(StreamSample.Lost)
        }

        class Up(val streams: StreamHub) : Hub {
            override fun stream(typeId: String): Flow<StreamSample> = streams.stream(typeId)
        }
    }
}

private fun CoroutineScope.job(): Job? = coroutineContext[Job]

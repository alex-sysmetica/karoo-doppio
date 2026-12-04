package com.alex.karoo.doppio.app.values

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.Gate
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Hold
import com.alex.karoo.doppio.app.core.values.LapGate
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why
import com.alex.karoo.doppio.app.core.values.derived.DerivedCalc
import com.alex.karoo.doppio.app.core.values.derived.DerivedInputs
import com.alex.karoo.doppio.app.core.values.derived.DerivedTable
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.karoo.StreamHub
import com.alex.karoo.doppio.app.store.RuntimeStore
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch

/**
 * Turns a value id into a flow of readings, from the link's streams: the one maker of readings.
 * [memory] keeps the ride memory of the derived values. [now] is wall-clock time, the clock of
 * the hold's deadlines and of the derived values' inputs. [scope] runs the readings and the
 * pins.
 *
 * - A stream value runs each sample through [Hold] with the row's key, and the hold's deadline
 *   is a timer here: the reading is made again then. A kept value (`ValueDef.keepsLast`) is held
 *   with no deadline. When the ride turns IDLE, everything a value remembers of the ride ends.
 * - A value gated on a lap (`Gate.LAP_DONE`) has no data before the lap-number stream says 2:
 *   the samples before it do not count.
 * - A derived value asks its calculation while each input streams. It keeps its last number
 *   while an input does not stream, and it waits for the first one the way the ride's
 *   navigation says ([DerivedState]). After each input change it asks the ride memory of its
 *   calculation and stores it when it differs, but not before it saw the ride in a phase that
 *   is not IDLE: before the first ride event the link says IDLE because it knows nothing, and
 *   the stored memory of a ride that goes on would be removed.
 *
 * One reading is shared by its collectors. It outlives its last one by [KEEP_AFTER_MS], as long
 * as its streams stay open, so a session that collects again at once finds it as it was.
 */
class ValueHub(
    private val link: KarooLink,
    private val catalogue: Catalogue,
    private val memory: RuntimeStore,
    private val now: () -> Long,
    private val scope: CoroutineScope,
) {
    private val hold = Hold()
    private val readings = ConcurrentHashMap<ValueId, Flow<Reading>>()
    private val pins = HashMap<ValueId, Job>()

    /** The stream of the lap number, which opens `Gate.LAP_DONE`. */
    private val lapStream by lazy {
        catalogue.byId(ValueIds.LAP_NUMBER)?.source as? SourceDef.Stream
    }

    /** Emits "no data yet" at once, then the stream's readings. */
    fun reading(id: ValueId): Flow<Reading> = readings.getOrPut(id) {
        val def = catalogue.byId(id) ?: return@getOrPut flowOf(NOT_YET)
        readingsOf(def).distinctUntilChanged().shareIn(
            scope,
            SharingStarted.WhileSubscribed(KEEP_AFTER_MS, replayExpirationMillis = 0),
            replay = 1,
        )
    }

    /**
     * [ids]: the value ids of every stored Blend. Keeps open the inputs of each pinned derived
     * value whose calculation keeps a memory; an empty set closes them.
     */
    fun pin(ids: Set<ValueId>) {
        val wanted = ids.filterTo(HashSet(), ::keepsMemory)
        synchronized(pins) {
            for (id in pins.keys - wanted) pins.remove(id)?.cancel()
            for (id in wanted - pins.keys) pins[id] = scope.launch { reading(id).collect() }
        }
    }

    private fun keepsMemory(id: ValueId): Boolean {
        val source = catalogue.byId(id)?.source as? SourceDef.Derived ?: return false
        return DerivedTable.of(source.calc).keepsMemory
    }

    /**
     * The readings of [def]. Every input, the ride and the timer reach one loop, so the state of
     * the value is only ever changed in one place. The loop never waits for a reader: a slow
     * one gets the newest reading.
     */
    private fun readingsOf(def: ValueDef): Flow<Reading> = channelFlow {
        val state = when (val source = def.source) {
            is SourceDef.Stream -> StreamState(def, source.typeId, source.fieldId, null)
            is SourceDef.StreamPair -> StreamState(def, source.typeId, source.aId, source.bId)
            is SourceDef.ZoneStream -> StreamState(def, source.typeId, source.fieldId, null)
            is SourceDef.Derived -> DerivedState(DerivedTable.of(source.calc))
        }
        val events = Channel<Event>(Channel.UNLIMITED)
        for (typeId in state.typeIds) {
            launch { link.stream(typeId).collect { events.send(Event.Sample(typeId, it)) } }
        }
        launch { link.ride.collect { events.send(Event.Ride(it)) } }
        if (state.readsNav) launch { link.nav.collect { events.send(Event.Nav(it)) } }
        // At once: a session has a first frame also when no input ever says anything.
        send(NOT_YET)
        var timer: Job? = null
        for (event in events) {
            state.on(event, now())
            timer?.cancel()
            timer = state.deadline()?.let { at ->
                launch {
                    delay(at - now())
                    events.send(Event.Deadline)
                }
            }
            send(state.reading)
        }
    }.conflate()

    private sealed interface Event {
        data class Sample(val typeId: String, val sample: StreamSample) : Event

        data class Ride(val phase: RidePhase) : Event

        data class Nav(val nav: NavSnapshot) : Event

        /** The deadline of a live reading's hold. */
        data object Deadline : Event
    }

    /**
     * What one value remembers. Only its loop touches it. It is built when its loop starts, with
     * the ride and the navigation as the link knows them then: an event queued before the link's
     * own is judged by them, never by a default.
     */
    private abstract inner class ValueState {
        /** The stream types it reads. */
        abstract val typeIds: Set<String>

        open val readsNav: Boolean = false

        abstract val reading: Reading

        protected var phase = link.ride.value
            private set

        /**
         * This loop saw the ride in a phase that is not IDLE. Before that the link's IDLE may be
         * its default and not the Karoo's word.
         */
        protected var rideSeen = phase != RidePhase.IDLE
            private set

        fun on(event: Event, nowMs: Long) {
            if (event is Event.Ride) {
                val ended = event.phase == RidePhase.IDLE && phase != RidePhase.IDLE
                phase = event.phase
                if (phase != RidePhase.IDLE) rideSeen = true
                if (ended) rideEnded(nowMs)
            }
            update(event, nowMs)
        }

        /** When the reading must be made again with nothing new: a live reading's hold ends. */
        abstract fun deadline(): Long?

        /** The ride turned IDLE: the value starts again as one that never had a number. */
        protected abstract fun rideEnded(nowMs: Long)

        protected abstract fun update(event: Event, nowMs: Long)
    }

    /** A value of one stream: [key] in its data point, and [extraKey] for an n-of-total pair. */
    private inner class StreamState(
        private val def: ValueDef,
        private val typeId: String,
        private val key: String,
        private val extraKey: String?,
    ) : ValueState() {
        private val lap = if (def.gate == Gate.LAP_DONE) GateState(lapStream) else null
        override val typeIds = setOfNotNull(typeId, lap?.source?.typeId)
        private var prev: Reading = NOT_YET
        private var last: StreamSample? = null

        private val open: Boolean get() = lap == null || lap.open

        override val reading: Reading get() = if (open) prev else NO_LAP_YET

        override fun deadline(): Long? = if (open) hold.deadline(prev) else null

        override fun rideEnded(nowMs: Long) {
            lap?.clear()
            prev = fresh(nowMs)
        }

        override fun update(event: Event, nowMs: Long) {
            when (event) {
                is Event.Sample -> {
                    val wasOpen = open
                    if (event.typeId == lap?.source?.typeId) lap.take(event.sample)
                    if (event.typeId == typeId) last = event.sample
                    prev = when {
                        !open -> NOT_YET
                        !wasOpen -> fresh(nowMs)
                        event.typeId == typeId -> next(event.sample, nowMs)
                        else -> prev
                    }
                }
                Event.Deadline -> if (open) last?.let { prev = next(it, nowMs) }
                is Event.Ride, is Event.Nav -> Unit
            }
        }

        private fun next(sample: StreamSample, nowMs: Long): Reading =
            hold.next(prev, sample, key, nowMs, extraKey, def.keepsLast)

        /** As if the last sample were the first: the value had no number before it. */
        private fun fresh(nowMs: Long): Reading {
            prev = NOT_YET
            return if (open) last?.let { next(it, nowMs) } ?: NOT_YET else NOT_YET
        }
    }

    /**
     * The lap gate of one value: the last lap number of [source] this ride. A stream that has
     * no number for a while keeps the gate as it was; the ride's end closes it.
     */
    private class GateState(val source: SourceDef.Stream?) {
        private var lapNumber: Double? = null

        val open: Boolean get() = LapGate.open(lapNumber)

        fun take(sample: StreamSample) {
            val point = sample as? StreamSample.Streaming ?: return
            point.values[source?.fieldId]?.takeIf { it.isFinite() }?.let { lapNumber = it }
        }

        fun clear() {
            lapNumber = null
        }
    }

    /**
     * A value Doppio works out with [calc]. Its rules:
     *
     * - While every input streams, the calculation answers, and its answer goes out as it is. A
     *   reason of its own (no POI ahead, off a climb) carries no last number.
     * - While an input does not stream after a number, the value keeps that number:
     *   `Held(last, what that input says)` with no deadline. So between two climbs, when the
     *   climb stream is `Idle`, the climb values keep the last climb's numbers.
     * - Before its first number, with an input that does not stream, the ride's navigation
     *   decides. Without a route or a destination the value takes that input's own reading, so
     *   it draws the word of its need (`No Route`). With one the calculation answers: a POI
     *   value waiting for its speed draws `--`, never `No Route` on a loaded route.
     */
    private inner class DerivedState(private val calc: DerivedCalc) : ValueState() {
        override val typeIds: Set<String> = calc.inputs.mapTo(LinkedHashSet()) { it.typeId }
        override val readsNav = true
        private val samples = HashMap<String, StreamSample>()
        private var nav = link.nav.value
        private var prev: Reading = NOT_YET

        override val reading: Reading get() = prev

        override fun deadline(): Long? = null

        override fun rideEnded(nowMs: Long) {
            prev = NOT_YET
        }

        override fun update(event: Event, nowMs: Long) {
            when (event) {
                is Event.Sample -> samples[event.typeId] = event.sample
                is Event.Nav -> nav = event.nav
                is Event.Ride -> Unit
                Event.Deadline -> return
            }
            var inputs = DerivedInputs(samples.toMap(), nav, phase, memory.ride.value, nowMs)
            if (calc.keepsMemory && rideSeen) {
                val kept = calc.memory(inputs)
                if (kept != inputs.memory) {
                    memory.setRide(kept)
                    inputs = inputs.copy(memory = kept)
                }
            }
            prev = next(inputs, nowMs)
        }

        private fun next(inputs: DerivedInputs, nowMs: Long): Reading {
            val dropped = typeIds.firstOrNull { samples[it] !is StreamSample.Streaming }
                ?: return calc.compute(inputs)
            // The one place of the rule for an input that does not stream: the climb stream's
            // Idle between two climbs keeps the last climb's numbers too, for now. For `--` there
            // instead, let the calculation answer here when `dropped` is the climb stream and its
            // sample is Idle.
            return if (prev.hadNumber() || nav.kind == NavKind.IDLE) {
                samples[dropped]?.let { hold.next(prev, it, key = null, nowMs, keepsLast = true) }
                    ?: prev
            } else {
                calc.compute(inputs)
            }
        }
    }

    private companion object {
        val NOT_YET = Reading.NoData(Why.NOT_YET)
        val NO_LAP_YET = Reading.NoData(Why.NO_LAP_YET)

        /** How long a reading outlives its last collector: as long as its streams stay open. */
        const val KEEP_AFTER_MS = StreamHub.STOP_AFTER_MS

        fun Reading.hadNumber(): Boolean =
            this is Reading.Live || this is Reading.Held || this is Reading.Stopped
    }
}

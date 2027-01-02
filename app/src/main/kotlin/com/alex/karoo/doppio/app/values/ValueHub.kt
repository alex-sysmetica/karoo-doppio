package com.alex.karoo.doppio.app.values

import com.alex.karoo.doppio.app.core.catalogue.AutoRule
import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.Gate
import com.alex.karoo.doppio.app.core.catalogue.Need
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.AutoPick
import com.alex.karoo.doppio.app.core.values.Hold
import com.alex.karoo.doppio.app.core.values.LapGate
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.NextStop
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why
import com.alex.karoo.doppio.app.core.values.derived.BootTime
import com.alex.karoo.doppio.app.core.values.derived.DerivedCalc
import com.alex.karoo.doppio.app.core.values.derived.DerivedInputs
import com.alex.karoo.doppio.app.core.values.derived.DerivedTable
import com.alex.karoo.doppio.app.core.values.derived.PoiCalcs
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.karoo.StreamHub
import com.alex.karoo.doppio.app.ride.RideLog
import com.alex.karoo.doppio.app.store.RuntimeStore
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What a value shows now: [reading] of the value [id], itself or a side of an auto-switch one. */
data class ShownReading(val id: ValueId, val reading: Reading)

/**
 * Turns a value id into a flow of readings, from the link's streams: the one maker of readings.
 * [memory] keeps the ride memory of the derived values. [now] is wall-clock time, the clock of
 * the hold's deadlines, of a late input and of the derived values' inputs, and [sinceBoot] the
 * clock nobody can set. [scope] runs the readings and the pins.
 *
 * - A stream value runs each sample through [Hold] with the row's key, and the hold's deadline
 *   is a timer here: the reading is made again then. A kept value (`ValueDef.keepsLast`) is held
 *   with no deadline. A number is kept within one ride only: what came before its start and what
 *   comes after its end is drawn while the stream gives it, and never kept ([ValueState]). A
 *   value that rests at zero (`ValueDef.restsAtZero`) is 0 while the Karoo says its stream is idle.
 * - The time to a sunrise or a sunset runs on while its stream is silent, as the Karoo's is for
 *   an hour after each ([SUN_COUNTDOWNS]). It is the one number that is kept over the start and
 *   the end of a ride.
 * - The distance and the time to the destination ([WAY_COUNTDOWNS]) go on in a ride while the Karoo
 *   works out a new way and sends no number: the metres the rider rides meanwhile are taken off
 *   ([Ridden]). So do the values of the way to a POI.
 * - A value gated on a lap (`Gate.LAP_DONE`) has no data before the lap-number stream says 2:
 *   the samples before it do not count.
 * - A value that needs a route (`Need.ROUTE`) and had no number has no data yet while the rider
 *   navigates, whatever its stream says: `No Route` is never drawn on a loaded route.
 * - A value of the way to its end ([WAY_VALUES]) drops its number when another navigation starts,
 *   and takes none of the one before, which the Karoo still sends then ([WayStart]).
 * - A value of the way to a POI or to the destination drops its number when the route ends in
 *   the ride, and says `NO_ROUTE` until the next one, what is left to climb and to descend
 *   too. The end of the route and the stream's own end come in any order. The climb values keep
 *   their number then.
 * - A derived value asks its calculation while each input streams. It keeps its last number
 *   while an input does not stream, and it waits for the first one the way the ride's
 *   navigation says ([DerivedState]). After each input change it asks the ride memory of its
 *   calculation and stores it when it differs, but not before it saw the ride in a phase that
 *   is not IDLE: before the first ride event the link says IDLE because it knows nothing, and
 *   the stored memory of a ride that goes on would be removed.
 * - An auto-switch value (`SourceDef.Auto`) has no reading of its own: [shown] says which of its
 *   two values shows now, with that value's reading ([AutoPick], [NextStop]).
 *
 * A failure while a value takes an event, in its calculation or in the store of the ride memory,
 * leaves it with no data until the next event, and goes to [log] once per value. It never ends
 * the value's readings.
 *
 * A field that trims its peaks (`FieldConfig.trimPeaks`) asks for a value as [DerivedCalc.trimmed]
 * has it: another reading, of the same memory. Any other value is the same for both.
 *
 * One reading is shared by its collectors. It outlives its last one by [KEEP_AFTER_MS], as long
 * as its streams stay open, so a session that collects again at once finds it as it was.
 */
class ValueHub(
    private val link: KarooLink,
    private val catalogue: Catalogue,
    private val memory: RuntimeStore,
    private val now: () -> Long,
    private val sinceBoot: () -> BootTime?,
    private val scope: CoroutineScope,
    private val log: RideLog,
) {
    private val hold = Hold()
    private val readings = ConcurrentHashMap<Asked, Flow<Reading>>()
    private val autos = ConcurrentHashMap<ValueId, Flow<ShownReading>>()
    private val pins = HashMap<ValueId, Job>()

    /**
     * The last distance to the end of a navigation, for the fields that are opened later: the Karoo
     * sends it again when the next navigation starts.
     */
    @Volatile private var lastLeft: LastLeft? = null

    /** How far it was to the end of the last route, for the fields that are opened later. */
    @Volatile private var lastTrueLeft: TrueLeft? = null

    /** The way back the rider is on, and the distance to the end when it was worked out. */
    @Volatile private var firstOfWayBack: Pair<NavSnapshot.WayBack, Double>? = null

    /** The POI the rider has left ([DerivedCalc.leftPoiM]), for fields that are opened later. */
    @Volatile private var lastLeftPoi: Double? = null

    /** The last number of each of [SUN_COUNTDOWNS]: it outlives the fields that show it. */
    private val countdowns = ConcurrentHashMap<ValueId, Countdown>()

    /** The values whose failure is in the log. */
    private val failed = ConcurrentHashMap.newKeySet<ValueId>()

    /** The stream of the lap number, which opens `Gate.LAP_DONE`. */
    private val lapStream by lazy {
        catalogue.byId(ValueIds.LAP_NUMBER)?.source as? SourceDef.Stream
    }

    /** The distance to the end of the way, and the distance of the ride. */
    private val leftStream by lazy { streamOf(ValueIds.DISTANCE_TO_DESTINATION) }
    private val riddenStream by lazy { streamOf(ValueIds.DISTANCE) }

    private fun streamOf(id: ValueId) = catalogue.byId(id)?.source as? SourceDef.Stream

    /** A value as a field asks for it: [trimmed] only where there is something to trim. */
    private data class Asked(val id: ValueId, val trimmed: Boolean)

    /** Emits "no data yet" at once, then the stream's readings. */
    fun reading(id: ValueId, trimmed: Boolean = false): Flow<Reading> {
        val trims = trimmed && calcOf(id)?.trimmed != null
        return readings.getOrPut(Asked(id, trims)) { readingOf(id, trims) }
    }

    private fun calcOf(id: ValueId): DerivedCalc? =
        (catalogue.byId(id)?.source as? SourceDef.Derived)?.let { DerivedTable.of(it.calc) }

    private fun readingOf(id: ValueId, trimmed: Boolean): Flow<Reading> {
        val def = catalogue.byId(id) ?: return flowOf(NOT_YET)
        return if (def.auto) shown(id).map { it.reading } else readingsOf(def, trimmed).shared()
    }

    /**
     * The value [id] shows and its reading: [id] itself, or the side an auto-switch value is on.
     * Fields with the same auto-switch value are always on the same side. [trimmed]: for a field
     * that trims its peaks.
     */
    fun shown(id: ValueId, trimmed: Boolean = false): Flow<ShownReading> {
        val auto = catalogue.byId(id)?.source as? SourceDef.Auto
            ?: return reading(id, trimmed).map { ShownReading(id, it) }
        return autos.getOrPut(id) {
            val sides = when (auto.rule) {
                AutoRule.NEXT_EVENT, AutoRule.CLIMB_FIRST -> sidesOf(auto)
                AutoRule.POI_FIRST -> stopsOf(auto)
            }
            sides.shared()
        }
    }

    private fun <T> Flow<T>.shared(): Flow<T> = distinctUntilChanged().shareIn(
        scope,
        SharingStarted.WhileSubscribed(KEEP_AFTER_MS, replayExpirationMillis = 0),
        replay = 1,
    )

    /**
     * Counts the starts and ends of rides: at each, a value that turns by [AutoPick] forgets its
     * side. Those of [nextStop] go by [rideStarts].
     */
    private val rideEdges by lazy {
        link.ride.map { it == RidePhase.IDLE }.distinctUntilChanged().drop(1)
            .scan(0) { edges, _ -> edges + 1 }
            .stateIn(scope, SharingStarted.Eagerly, 0)
    }

    /**
     * The sides of [auto], one after the other. The choice is made at each reading of either side,
     * and once more when the event that shows is over. The two readings of one moment come one
     * after the other, so a new side, and numbers of another way, wait [SETTLE_MS] for the other
     * reading before they show or are remembered, and the choice is made again from both. So does
     * the first word of one side while the other has said nothing, at the start and on the next
     * way after an old one: the field would show the wrong side first.
     *
     * The side is remembered while no field shows the value, so a field on another page comes back
     * as it was. A ride that starts or ends forgets it.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun sidesOf(auto: SourceDef.Auto): Flow<ShownReading> {
        val first = requireNotNull(catalogue.byId(auto.first))
        val second = requireNotNull(catalogue.byId(auto.second))
        val pick = AutoPick(auto.rule)
        var ride = rideEdges.value
        return channelFlow {
            var on = pick.side(null, null)
            var heardAny = false
            combine(reading(first.id), reading(second.id), rideEdges, ::Triple)
                .collectLatest { (a, b, edges) ->
                    if (edges != ride) pick.forget()
                    ride = edges
                    while (true) {
                        val up = AutoPick.number(first, a, now())
                        val down = AutoPick.number(second, b, now())
                        val next = pick.side(up, down)
                        val alone = !heardAny && (a == NOT_YET) != (b == NOT_YET)
                        if (next != on || alone || pick.startsAnew(up, down)) delay(SETTLE_MS)
                        heardAny = a != NOT_YET || b != NOT_YET
                        on = next
                        // Counted on in a gap they are no word of the Karoo: the real ones may be
                        // larger again on the same way.
                        val counted = auto.rule == AutoRule.CLIMB_FIRST &&
                            (a is Reading.Held || b is Reading.Held)
                        if (!counted || pick.startsAnew(up, down)) pick.keep(up, down)
                        val isFirst = next == AutoPick.Side.FIRST
                        val def = if (isFirst) first else second
                        val shows = if (isFirst) a else b
                        val left = if (isFirst) up else down
                        if (left == null || auto.rule != AutoRule.NEXT_EVENT) {
                            send(ShownReading(def.id, shows))
                            break
                        }
                        send(ShownReading(def.id, AutoPick.coming(def, shows, left)))
                        // Only a clock value is over with nothing new from its stream.
                        if (def.format != FormatId.CLOCK) break
                        delay((AutoPick.untilNext(left) * MS_PER_S).toLong() + 1)
                    }
                }
        }.conflate()
    }

    /**
     * What the rider comes to next, for every value of [AutoRule.POI_FIRST]: one rule and one place
     * on the route for all of them, so two such values in one field turn at the same moment.
     */
    private val nextStop: Flow<NextStop.Side> by lazy {
        val row = requireNotNull(catalogue.byId(ValueIds.DOPPIO_TO_POI))
        val stop = NextStop()
        var rides = rideStarts.value
        val places = loopOf(row, { DerivedState(row, PoiCalcs.PLACE) }) { state ->
            state.nav to (state.reading as? Reading.Live)?.value
        }
        combine(places, rideStarts) { (nav, alongM), starts ->
            if (starts != rides) stop.startAnew()
            rides = starts
            stop.take(nav, alongM)
        }.shared()
    }

    /**
     * Counts the starts of rides. The end of one is none: the rider still stands at the finish, and
     * the ride can end before the navigation does.
     */
    private val rideStarts by lazy {
        link.ride.map { it == RidePhase.IDLE }.distinctUntilChanged().drop(1)
            .scan(0) { starts, isIdle -> if (isIdle) starts else starts + 1 }
            .stateIn(scope, SharingStarted.Eagerly, 0)
    }

    /**
     * The sides of [auto], which turns by [nextStop]. A side may be an auto-switch value itself, so
     * what goes out is what that side shows, with its own id.
     *
     * A side can lose its number a moment before the other one is on, and the other one's number
     * can come a moment after. So both wait [SETTLE_MS]: a field never says `--` in between. A
     * reading that comes meanwhile does not begin the wait anew, or two values of one field would
     * turn apart.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun stopsOf(auto: SourceDef.Auto): Flow<ShownReading> = channelFlow {
        var on: NextStop.Side? = null
        var had = false
        var waitsFromMs: Long? = null
        combine(shown(auto.first), shown(auto.second), nextStop, ::Triple)
            .collectLatest { (toPoi, toDestination, side) ->
                val shows = if (side == NextStop.Side.POI) toPoi else toDestination
                val has = shows.reading.hadNumber()
                if (had && !has || on != null && side != on) {
                    val fromMs = waitsFromMs ?: steadyMs().also { waitsFromMs = it }
                    delay(fromMs + SETTLE_MS - steadyMs())
                }
                waitsFromMs = null
                on = side
                had = has
                send(shows)
            }
    }.conflate()

    /**
     * [ids]: the value ids of every stored Blend. Keeps open the inputs of each pinned value that
     * remembers the ride: a derived one whose calculation keeps a memory, and one that turns by
     * [nextStop], which follows the rider along the route on every page. An empty set closes them.
     */
    fun pin(ids: Set<ValueId>) {
        val wanted = ids.filterTo(HashSet()) { keepsMemory(it) || turnsByStops(it) }
        synchronized(pins) {
            for (id in pins.keys - wanted) pins.remove(id)?.cancel()
            for (id in wanted - pins.keys) {
                val kept = if (turnsByStops(id)) nextStop else reading(id)
                pins[id] = scope.launch { kept.collect() }
            }
        }
    }

    private fun turnsByStops(id: ValueId): Boolean =
        (catalogue.byId(id)?.source as? SourceDef.Auto)?.rule == AutoRule.POI_FIRST

    private fun keepsMemory(id: ValueId): Boolean = calcOf(id)?.keepsMemory == true

    private fun readingsOf(def: ValueDef, trimmed: Boolean): Flow<Reading> =
        loopOf(def, { stateOf(def, trimmed) }) { it.reading }

    private fun stateOf(
        def: ValueDef,
        trimmed: Boolean,
    ): ValueState = when (val source = def.source) {
        is SourceDef.Stream -> StreamState(def, source.typeId, source.fieldId, null)
        is SourceDef.StreamPair -> StreamState(def, source.typeId, source.aId, source.bId)
        is SourceDef.ZoneStream -> StreamState(def, source.typeId, source.fieldId, null)
        is SourceDef.Derived -> {
            val calc = DerivedTable.of(source.calc)
            DerivedState(def, calc.trimmed?.takeIf { trimmed } ?: calc)
        }
        is SourceDef.Auto -> error("${def.id.value} has no reading of its own")
    }

    /**
     * What [say] makes of the state [make] builds for [def]. Every input, the ride and the timer
     * reach one loop, so the state is only ever changed in one place. The loop never waits for a
     * reader: a slow one gets the newest word.
     */
    private fun <T> loopOf(
        def: ValueDef,
        make: () -> ValueState,
        say: (ValueState) -> T,
    ): Flow<T> = channelFlow {
        val state = make()
        val events = Channel<Event>(Channel.UNLIMITED)
        for (typeId in state.typeIds) {
            launch { link.stream(typeId).collect { events.send(Event.Sample(typeId, it)) } }
        }
        launch { link.ride.collect { events.send(Event.Ride(it)) } }
        if (state.readsNav) launch { link.nav.collect { events.send(Event.Nav(it)) } }
        // At once: a session has a first frame also when no input ever says anything.
        send(say(state))
        var timer: Job? = null
        for (event in events) {
            try {
                state.on(event, now())
            } catch (e: Exception) {
                state.forget()
                if (failed.add(def.id)) log.e("value.failed id=${def.id.value}", e)
            }
            timer?.cancel()
            timer = state.deadline()?.let { at ->
                launch {
                    delay(at - now())
                    events.send(Event.Deadline)
                }
            }
            send(say(state))
        }
    }.conflate()

    /** The number [live] of a sun countdown that came at [atMs] of [steadyMs]. */
    private data class Countdown(val live: Reading.Live, val atMs: Long)

    /** A clock for a time that passes: no time setting moves it, where the device has one. */
    private fun steadyMs(): Long = sinceBoot()?.upMs ?: now()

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
    private abstract inner class ValueState(private val def: ValueDef) {
        /** The stream types it reads, [helpers] included. */
        abstract val typeIds: Set<String>

        /** Those that only help it through a gap: they say nothing about its own number. */
        protected abstract val helpers: Set<String>

        abstract val readsNav: Boolean

        val reading: Reading get() = if (routeEnded) NO_ROUTE else current

        /** The reading as the streams and the ride make it. */
        protected abstract val current: Reading

        var nav = link.nav.value
            private set

        /**
         * This loop saw the end of the route, and the value drops its number then: what the
         * streams still say is about the route that is gone.
         */
        private var routeEnded = false

        protected var phase = link.ride.value
            private set

        /**
         * This loop saw the ride in a phase that is not IDLE. Before that the link's IDLE may be
         * its default and not the Karoo's word.
         */
        protected var rideSeen = phase != RidePhase.IDLE
            private set

        /** The ride started after the last sample: the number drawn is from before it. */
        private var sampleIsOlder = false

        /**
         * Whether a kept number is one of this ride, so that a gap may keep it. The ride and the
         * streams reach the loop in any order: a stream can give the finished ride's number after
         * the ride's end, and end it only once the next ride has started.
         */
        private val rideGoesOn: Boolean get() = phase != RidePhase.IDLE || !rideSeen

        fun on(event: Event, nowMs: Long) {
            if (event is Event.Ride) {
                val before = phase
                phase = event.phase
                if (phase != RidePhase.IDLE) rideSeen = true
                if (before != RidePhase.IDLE && phase == RidePhase.IDLE) rideEnded(nowMs)
                if (before == RidePhase.IDLE && phase != RidePhase.IDLE) {
                    rideStarted(nowMs)
                    sampleIsOlder = true
                }
            }
            if (event is Event.Nav) {
                val ended = nav.kind != NavKind.IDLE && event.nav.kind == NavKind.IDLE
                val isNew = event.nav.kind != NavKind.IDLE && !event.nav.leadsWhere(nav)
                val before = nav
                nav = event.nav
                if (isNew) navigationStarted(before)
                if (nav.kind != NavKind.IDLE) routeEnded = false
                if (ended && def.gate == Gate.ROUTE) {
                    routeEnded = true
                    forget()
                }
            }
            update(event, nowMs)
            if (event is Event.Sample && event.typeId !in helpers) sampleIsOlder = false
        }

        /** When the reading must be made again with nothing new: a live reading's hold ends. */
        abstract fun deadline(): Long?

        /** The ride turned IDLE: the value starts again as one that never had a number. */
        protected abstract fun rideEnded(nowMs: Long)

        /**
         * The ride turned from IDLE to another phase: the value starts again too. This is also
         * the first ride event after a restart in the middle of a ride, so the lap gate stays as
         * it is: the lap number can come before that event.
         */
        protected abstract fun rideStarted(nowMs: Long)

        protected abstract fun update(event: Event, nowMs: Long)

        /**
         * The rider starts to navigate, or changes to another route or destination. [before]: the
         * navigation until now.
         */
        protected open fun navigationStarted(before: NavSnapshot) = Unit

        /** No number any more, as if none had come: what is drawn now can be wrong. */
        abstract fun forget()

        /**
         * What a gap may hold of this reading. A number that is kept with no end ([keepsLast]) is
         * one of a ride; a live one is held for a moment between two rides too.
         */
        protected fun Reading.ofThisRide(keepsLast: Boolean): Reading =
            if (!sampleIsOlder && !routeEnded && (rideGoesOn || !keepsLast)) this else NOT_YET
    }

    /**
     * A value of one stream: [key] in its data point, and [extraKey] for an n-of-total pair. One
     * that needs a route reads the navigation too, for the word it draws without a number.
     */
    private inner class StreamState(
        private val def: ValueDef,
        private val typeId: String,
        private val key: String,
        private val extraKey: String?,
    ) : ValueState(def) {
        private val lap = if (def.gate == Gate.LAP_DONE) GateState(lapStream) else null
        private val ridden = if (def.id in WAY_COUNTDOWNS) riddenOf(leftStream) else null
        private val start =
            if (def.id in WAY_VALUES) leftStream?.let { WayStart(it, lastLeft, nav) } else null
        private val own = setOfNotNull(typeId, lap?.source?.typeId)
        override val typeIds =
            own + ridden?.typeIds.orEmpty() + setOfNotNull(start?.source?.typeId)
        override val helpers = typeIds - own
        private val needsRoute = def.needs == Need.ROUTE
        override val readsNav = needsRoute || start != null
        private val isCountdown = def.id in SUN_COUNTDOWNS
        private val needsTotal = (def.source as? SourceDef.StreamPair)?.needsTotal ?: true

        /** The last number of a [WAY_COUNTDOWNS] value, and the metres left when it came. */
        private var ofWay: Pair<Reading.Live, Double>? = null

        /**
         * Another navigation started, and what the stream gives is still the number of the one
         * before: no number is taken from it. It ends with a point without the number. Not every
         * stream has one, so it ends as well with the first distance of the new way, whose
         * numbers all come within the same second or so.
         */
        private var isOld = start?.isKnown == false

        /** The number can be an old one that nobody saw before: nothing goes on from it. */
        private var mayBeOld = start?.starting == true
        private var prev: Reading = NOT_YET
        private var last: StreamSample? = null

        private val open: Boolean get() = lap == null || lap.open

        override val current: Reading
            get() = when {
                !open -> if (lap?.heard == false) NOT_YET else NO_LAP_YET
                needsRoute && nav.kind != NavKind.IDLE && !prev.hadNumber() -> NOT_YET
                else -> prev
            }

        override fun deadline(): Long? = when {
            !open -> null
            isCountdown && prev is Reading.Held -> now() + COUNT_MS
            else -> hold.deadline(prev)
        }

        override fun rideEnded(nowMs: Long) {
            lap?.clear()
            prev = fresh(nowMs)
        }

        override fun rideStarted(nowMs: Long) {
            prev = fresh(nowMs)
        }

        override fun forget() {
            prev = NOT_YET
        }

        /** The number is of the way before, unless the first one of the new way came already. */
        override fun navigationStarted(before: NavSnapshot) {
            if (start == null) return
            start.startAnew()
            ofWay = null
            isOld = !start.isKnown && !last.isGap()
            mayBeOld = start.starting
            prev = fresh(now())
        }

        /** A point that has other keys, but not the number of this value. */
        private fun StreamSample?.isGap(): Boolean =
            this is StreamSample.Streaming && values[key] == null

        /** The next [sample] of the distance to the end of the way. */
        private fun takeLeft(start: WayStart, sample: StreamSample) {
            val isOldLeft = start.take(sample, nav)
            start.ofWay?.let { lastLeft = it }
            if (!start.starting && !start.inGap) mayBeOld = false
            // What another stream gave last can be an old number still: it counts from its next.
            when {
                start.source.typeId == typeId -> isOld = isOldLeft
                start.isKnown -> isOld = false
            }
        }

        /** The next [sample] of its own stream. */
        private fun takeOwn(sample: StreamSample) {
            last = sample
            if (start == null || !sample.isGap()) return
            if (mayBeOld) prev = NOT_YET
            mayBeOld = false
            isOld = false
        }

        override fun update(event: Event, nowMs: Long) {
            when (event) {
                is Event.Sample -> {
                    val wasOpen = open
                    ridden?.take(event.typeId, event.sample)
                    if (event.typeId == lap?.source?.typeId) lap.take(event.sample)
                    if (event.typeId == start?.source?.typeId) takeLeft(start, event.sample)
                    if (event.typeId == typeId) takeOwn(event.sample)
                    prev = when {
                        !open -> NOT_YET
                        !wasOpen -> fresh(nowMs)
                        event.typeId == typeId -> next(event.sample, nowMs)
                        else -> riddenOn(prev)
                    }
                }
                Event.Deadline -> if (open) last?.let { prev = next(it, nowMs) }
                is Event.Ride, is Event.Nav -> Unit
            }
        }

        private fun next(sample: StreamSample, nowMs: Long): Reading {
            // The sun does not ask whether a ride starts or ends.
            val before = if (isCountdown) counted() else prev.ofThisRide(def.keepsLast)
            val made = hold.next(
                before, if (isOld) NO_NUMBER else sample, key, nowMs, extraKey, def.keepsLast,
                def.restsAtZero, needsTotal,
            )
            if (made is Reading.Live && !mayBeOld) ofWay = ridden?.leftM?.let { made to it }
            return if (isCountdown) countedOn(made) else riddenOn(made)
        }

        /**
         * [made] in a gap of the way: as much less as the way got shorter since the number came.
         * The time comes back a moment after the distance, so it goes on with the new way at once.
         * In breadcrumb navigation the Karoo works out no way, so the number stays as it is.
         */
        private fun riddenOn(made: Reading): Reading {
            val (live, thenM) = ofWay ?: return made
            val nowM = ridden?.leftM
            val inGap = made is Reading.Held && last is StreamSample.Streaming
            val leads = nav.kind != NavKind.IDLE && !nav.breadcrumb
            if (!inGap || nowM == null || thenM <= 0 || !leads) return made
            return made.copy(last = live.copy(value = live.value * nowM / thenM))
        }

        /**
         * What a sun countdown goes on from in a gap: the last reading. One that is new on the
         * screen has none, and takes the number another field left.
         */
        private fun counted(): Reading {
            if (prev.hadNumber()) return prev
            val left = countdowns[def.id]?.takeIf { steadyMs() - it.atMs < COUNTED_FOR_MS }
            return left?.live ?: prev
        }

        /** [made] with the time that passed since the Karoo gave its number taken off. */
        private fun countedOn(made: Reading): Reading = when (made) {
            is Reading.Live -> made.also { countdowns[def.id] = Countdown(it, steadyMs()) }
            is Reading.Held -> countdowns[def.id]?.let { (live, atMs) ->
                val unit = RawUnits.of(def)
                val left = unit.toBase(live.value) - (steadyMs() - atMs) / MS_PER_S.toDouble()
                val shown = if (left > 0) left else AutoPick.untilNext(left)
                made.copy(last = Reading.Live(unit.toRaw(shown)))
            } ?: made
            else -> made
        }

        /** As if the last sample were the first: the value had no number before it. */
        private fun fresh(nowMs: Long): Reading {
            prev = NOT_YET
            return if (open) last?.let { next(it, nowMs) } ?: NOT_YET else NOT_YET
        }
    }

    /**
     * The lap gate of one value: the last lap number of [source] this ride. A stream that has
     * no number for a while keeps the gate as it was; the ride's end closes it. Before the stream
     * has said anything ([heard]) it is not known that there is no lap yet.
     */
    private class GateState(val source: SourceDef.Stream?) {
        private var lapNumber: Double? = null

        val open: Boolean get() = LapGate.open(lapNumber)

        var heard = source == null
            private set

        fun take(sample: StreamSample) {
            heard = true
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
     * - In a gap ([DerivedCalc.isGap]) the value goes on from its last number by what the rider
     *   rides ([DerivedCalc.goOn]), however long the gap is. Where the ride's distance is not
     *   known, it keeps the last number for the hold's time. After that the calculation answers.
     *   It does the same for [LATE_MS] while a part of the inputs is late ([DerivedCalc.isLate]).
     * - While an input does not stream after a number, the value keeps that number:
     *   `Held(last, what that input says)` with no deadline. So between two climbs, when the
     *   climb stream is `Idle`, the climb values keep the last climb's numbers. An input that ended
     *   for good ([DerivedCalc.isOver]) keeps nothing: the calculation answers.
     * - A route or a destination that starts, starts the way to it anew: the last number is
     *   dropped, and so is the old distance, which the Karoo still sends then ([WayLeft]).
     * - An arrival time stays as it is until it moves by [STEADY_MS]. It is a clock plus a
     *   distance over a speed, which come one after the other, so it shakes by a second or two
     *   and would show two minutes in turns. A time that is left shakes for the same reason, and
     *   would step a second back in its countdown: it stays until it falls, or rises by
     *   [STEADY_LEFT_MS].
     * - Before its first number, with an input that does not stream, the ride's navigation
     *   decides. Without a route or a destination the value takes that input's own reading, so
     *   it draws the word of its need (`No Route`). With one the calculation answers: a POI
     *   value waiting for its speed draws `--`, never `No Route` on a loaded route. A reason of
     *   its own counts once each input has said something: until then the value is not there yet.
     */
    private inner class DerivedState(
        private val def: ValueDef,
        private val calc: DerivedCalc,
    ) : ValueState(def) {
        private val inputIds: Set<String> = calc.inputs.mapTo(LinkedHashSet()) { it.typeId }
        private val readIds = inputIds + calc.alsoReads.map { it.typeId }
        private val ridden = riddenOf(calc.wayLeft)
        override val typeIds = readIds + ridden?.typeIds.orEmpty()
        override val helpers = typeIds - inputIds
        override val readsNav = true
        private val samples = HashMap<String, StreamSample>()
        private val wayLeft = calc.wayLeft?.let { WayLeft(it, lastLeft, lastTrueLeft, nav) }
        private var prev: Reading = NOT_YET

        /** The inputs of the last number the calculation gave, and the ride's distance of them. */
        private var last: DerivedInputs? = null
        private var lastAtM: Double? = null

        /** Since when a part of the inputs is late. */
        private var lateFromMs: Long? = null

        /** The POI the rider has left, as every value of the way to a POI sees it. */
        private var leftPoi: Double? = lastLeftPoi

        override val current: Reading get() = prev

        override fun deadline(): Long? = hold.deadline(prev)

        override fun navigationStarted(before: NavSnapshot) {
            if (wayLeft == null) return
            dropLast()
            wayLeft.startAnew(before, nav, steadyMs())
            if (wayLeft.trueLeft == null) lastTrueLeft = null
            samples.computeIfPresent(wayLeft.source.typeId) { _, last -> wayLeft.cleaned(last) }
        }

        /** The last number is of another way: nothing goes on from it. */
        private fun dropLast() {
            prev = NOT_YET
            last = null
        }

        /**
         * The number that came first for the way back the rider is on. It is kept for a field that
         * is opened on that way: it never saw that number itself.
         */
        private fun firstLeft(): Double? {
            val back = nav.wayBack
            if (wayLeft == null || back == null) return null
            wayLeft.first?.let { firstOfWayBack = back to it }
            return firstOfWayBack?.takeIf { (of, _) -> of == back }?.second
        }

        override fun rideEnded(nowMs: Long) {
            prev = NOT_YET
        }

        override fun rideStarted(nowMs: Long) {
            prev = NOT_YET
            wayLeft?.rideStarted()
        }

        override fun forget() {
            prev = NOT_YET
        }

        override fun update(event: Event, nowMs: Long) {
            when (event) {
                is Event.Sample -> {
                    val isLeft = event.typeId == wayLeft?.source?.typeId
                    val starting = wayLeft?.starting == true
                    val sample = if (isLeft) {
                        wayLeft.take(event.sample, nav, steadyMs(), ridden?.rideM)
                    } else {
                        event.sample
                    }
                    if (starting && wayLeft?.inGap == true) dropLast()
                    if (event.typeId in readIds) samples[event.typeId] = sample
                    ridden?.take(event.typeId, sample)
                    wayLeft?.ofWay?.let { lastLeft = it }
                    wayLeft?.trueLeft?.let { lastTrueLeft = it }
                }
                is Event.Ride, is Event.Nav, Event.Deadline -> Unit
            }
            var inputs = DerivedInputs(
                samples.toMap(), nav, phase, memory.ride.value, nowMs, sinceBoot(), firstLeft(),
                leftPoi, memory.climb, memory.air,
            )
            if (wayLeft != null) {
                leftPoi = calc.leftPoiM(inputs)
                lastLeftPoi = leftPoi
                inputs = inputs.copy(leftPoiM = leftPoi)
            }
            if (calc.keepsMemory && rideSeen) {
                val kept = calc.memory(inputs)
                if (kept != inputs.memory) {
                    memory.setRide(kept)
                    inputs = inputs.copy(memory = kept)
                }
                val climb = calc.climb(inputs)
                if (climb != inputs.climb) {
                    memory.setClimb(climb)
                    inputs = inputs.copy(climb = climb)
                }
                val air = calc.air(inputs)
                if (air != inputs.air) {
                    memory.setAir(air)
                    inputs = inputs.copy(air = air)
                }
            }
            prev = next(inputs, nowMs)
        }

        /** What the last number is by now, while the calculation's inputs are in a gap. */
        private fun inGap(inputs: DerivedInputs, nowMs: Long): Reading? {
            lateFromMs = if (calc.isLate(inputs)) lateFromMs ?: nowMs else null
            val isLate = lateFromMs?.let { nowMs - it < LATE_MS } == true
            if (!isLate && !calc.isGap(inputs)) return null
            val before = prev.ofThisRide(keepsLast = false)
            val from = last
            // Between two rides its distance stands still, whatever the rider does.
            val riddenM = ridden?.takeIf { phase != RidePhase.IDLE }?.since(lastAtM)
            if (before.hadNumber() && from != null && riddenM != null) {
                val made = calc.goOn(from, inputs, riddenM)?.let(::steady)
                if (made is Reading.Live) return Reading.Held(made, NO_KEY, untilMs = null)
            }
            return hold.next(before, NO_NUMBER, key = null, nowMs) as? Reading.Held
        }

        private fun computed(inputs: DerivedInputs): Reading = steady(calc.compute(inputs))
            .also {
                if (it is Reading.Live) {
                    last = inputs
                    lastAtM = ridden?.fromM
                }
            }

        /** [made], or what came before it when it is still nearly the same. */
        private fun steady(made: Reading): Reading {
            val isClock = def.format == FormatId.CLOCK
            if (!isClock && def.format != FormatId.DURATION || made !is Reading.Live) return made
            val last = when (val before = prev) {
                is Reading.Live -> before
                is Reading.Held -> before.last
                else -> return made
            }
            val more = made.value - last.value
            val isSteady = if (isClock) abs(more) < STEADY_MS else more > 0 && more < STEADY_LEFT_MS
            return if (isSteady) last else made
        }

        private fun next(inputs: DerivedInputs, nowMs: Long): Reading {
            val dropped = inputIds.firstOrNull { samples[it] !is StreamSample.Streaming }
                ?: return inGap(inputs, nowMs) ?: computed(inputs)
            if (calc.isOver(inputs)) return calc.compute(inputs)
            // The one place of the rule for an input that does not stream: the climb stream's
            // Idle between two climbs keeps the last climb's numbers too, for now. For `--` there
            // instead, let the calculation answer here when `dropped` is the climb stream and its
            // sample is Idle.
            val held = prev.ofThisRide(keepsLast = true)
            return if (held.hadNumber() || nav.kind == NavKind.IDLE) {
                samples[dropped]?.let { hold.next(held, it, key = null, nowMs, keepsLast = true) }
                    ?: held
            } else {
                val made = calc.compute(inputs)
                if (made.hadNumber() || samples.keys.containsAll(inputIds)) made else NOT_YET
            }
        }
    }

    private fun riddenOf(left: SourceDef.Stream?): Ridden? =
        riddenStream?.let { ofRide -> left?.let { Ridden(it, ofRide) } }

    /**
     * What the rider rode since the last distance to the end of the way ([left]) came, by the
     * distance of the ride ([ofRide]). The Karoo sends no [left] while it works out a new way: for
     * a second mostly, and for up to 66 s on a drive. Nobody knows the new way before it does, so
     * the metres ridden are taken off the old one, wherever the rider goes.
     */
    private class Ridden(private val left: SourceDef.Stream, private val ofRide: SourceDef.Stream) {
        private var lastM: Double? = null

        /** The distance of the ride now, and when [lastM] came. */
        var rideM: Double? = null
            private set
        var fromM: Double? = null
            private set

        val typeIds: Set<String> get() = setOf(left.typeId, ofRide.typeId)

        /**
         * The metres ridden since the ride's distance was [atM], or since [lastM] came. `null`
         * when that is not known, or of another ride than then.
         */
        fun since(atM: Double? = fromM): Double? {
            val now = rideM ?: return null
            val from = atM ?: fromM ?: return null
            return (now - from).takeIf { it >= 0 }
        }

        /** What is left of the way now: all of it as long as the ride's distance is not known. */
        val leftM: Double?
            get() {
                val then = lastM ?: return null
                val since = if (rideM == null) 0.0 else since()
                return since?.let { (then - it).coerceAtLeast(0.0) }
            }

        fun take(typeId: String, sample: StreamSample) {
            val values = (sample as? StreamSample.Streaming)?.values ?: return
            if (typeId == ofRide.typeId) {
                rideM = values.metres(ofRide) ?: rideM
                fromM = fromM ?: rideM
            }
            if (typeId == left.typeId) {
                lastM = values.metres(left) ?: return
                fromM = rideM
            }
        }

        private fun Map<String, Double>.metres(of: SourceDef.Stream): Double? =
            get(of.fieldId)?.takeIf { it.isFinite() }?.let(RawUnits.DISTANCE::toBase)
    }

    /**
     * The last distance to the end of the route [way] that can be true: [m] at [atMs] of
     * [steadyMs], when the distance of the ride was [rideM].
     */
    private data class TrueLeft(
        val way: NavSnapshot,
        val m: Double,
        val atMs: Long,
        val rideM: Double?,
    ) {
        /** What is left of it once the ride's distance is [nowM]. */
        fun at(nowM: Double?): Double {
            val since = if (nowM == null || rideM == null) 0.0 else nowM - rideM
            return (m - since.coerceAtLeast(0.0)).coerceAtLeast(0.0)
        }

        /** Whether the rider had the time to ride [leftM] by [nowMs]. */
        fun canBeRidden(leftM: Double, nowMs: Long): Boolean =
            leftM <= (nowMs - atMs) / MS_PER_S.toDouble() * FASTEST_M_PER_S
    }

    /** The distance [m] to the end of [way], as the Karoo gave it on that way. */
    private data class LastLeft(val m: Double, val way: NavSnapshot)

    /**
     * How a navigation starts, by the distance to its end ([source]). The Karoo goes on with the
     * number of the one before: for a second while the rider moves, and until they move on when
     * they stand. Or it sends its last one again, however old. Then it sends none while it works
     * out the way, and then the new one. The old number is taken for none.
     *
     * It is known by its size, as it goes on from the last one ([OLD_WAY]). No clock ends that, as
     * a rider can stand for long. Should no point without a number come at all, the numbers count
     * once the rider is that far on.
     *
     * An old number that no value of this kind saw before is not known by its size, and is read as
     * the new one until the Karoo works out the way. It must not be gone on from then ([starting]).
     * A value that is first shown after the start, on the way [nav], knows the last number from
     * [before] that, and which way it was of.
     */
    private class WayStart(val source: SourceDef.Stream, before: LastLeft?, nav: NavSnapshot) {
        /**
         * The last number that came while the rider navigated: at first the one from before this
         * value was shown.
         */
        private var last: Double? = before?.m

        /** The last number that is of the way it came on, and not of the one before. */
        var ofWay: LastLeft? = before
            private set

        /** The last number, whether the rider navigated or not. */
        private var latest: Double? = null

        /** The last number of the navigation before, until the Karoo says anything else. */
        private var old: Double? = null

        /** The last point of the Karoo had no number. */
        var inGap = false
            private set

        /**
         * Another navigation started, and the Karoo has not begun to work out its way: the numbers
         * can still be old ones. Only until the rider is [OLD_WAY] on from the first of them
         * ([startM]), as an old number does not go on for that long.
         */
        var starting = false
            private set
        private var startM: Double? = null

        /** A number of the way the rider is on came, or none of another way was ever seen. */
        var isKnown = true
            private set

        init {
            val isLater = nav.kind != NavKind.IDLE && before?.way?.leadsWhere(nav) == false
            if (isLater) startAnew()
        }

        /** Another navigation starts. Its first number can have come just before. */
        fun startAnew() {
            old = last.takeUnless { inGap }
            isKnown = last?.let { of -> latest?.let { abs(it - of) >= OLD_WAY } ?: false } ?: true
            starting = !inGap
            startM = null
        }

        /** The next [sample] of the Karoo. Whether its number is of the navigation before. */
        fun take(sample: StreamSample, nav: NavSnapshot): Boolean {
            val number = (sample as? StreamSample.Streaming)?.values?.get(source.fieldId)
            if (number == null) {
                inGap = sample is StreamSample.Streaming
                if (inGap) {
                    old = null
                    starting = false
                }
                return false
            }
            latest = number
            if (nav.kind != NavKind.IDLE) last = number
            if (isOld(number)) return true
            if (nav.kind != NavKind.IDLE) ofWay = LastLeft(number, nav)
            old = null
            inGap = false
            isKnown = true
            if (starting) {
                val from = startM ?: number
                startM = from
                starting = abs(number - from) < OLD_WAY
            }
            return false
        }

        fun isOld(number: Double): Boolean {
            val before = old ?: return false
            return abs(number - before) < OLD_WAY
        }
    }

    /**
     * The input of a value that belongs to one navigation: how far it is to the end, with no number
     * of the one before ([WayStart]).
     *
     * On a loop the start is the end as well, and the Karoo can take the one for the other: it
     * says that nothing is left while the rider stands at the start, for as long as they stand
     * there (KE-210). An end that nobody can have ridden to since the last distance ([believed]),
     * or that is the first word on a route that starts, is not believed: the last distance goes
     * on, less what the rider rode since, or the whole route is left.
     */
    private class WayLeft(
        val source: SourceDef.Stream,
        lastBefore: LastLeft?,
        trueLeftBefore: TrueLeft?,
        nav: NavSnapshot,
    ) {
        private val start = WayStart(source, lastBefore, nav)

        /** The last number that is of the way it came on. */
        val ofWay: LastLeft? get() = start.ofWay

        /** The last point of the Karoo had no number. */
        val inGap: Boolean get() = start.inGap

        /** The numbers can still be of the navigation before. */
        val starting: Boolean get() = start.starting

        /** The last distance on a route that can be true. */
        var trueLeft: TrueLeft? = trueLeftBefore
            private set

        /** This value saw the navigation or a ride start: its first word is about the start. */
        private var sawStart = false

        /** What was handed out for the last number, when that was not believed. */
        private var made: Double? = null

        /** [made] of the navigation before. */
        private var oldMade: Double? = null

        /**
         * The first number after a gap: how long the way was when it was worked out. `null` when
         * the gap was not seen.
         */
        var first: Double? = null
            private set

        /** Another navigation starts at [nowMs]: [now], after [before]. */
        fun startAnew(before: NavSnapshot, now: NavSnapshot, nowMs: Long) {
            start.startAnew()
            first = null
            oldMade = made
            made = null
            // To a place on the way the route is only left for a while.
            if (now.onTheWay) return
            sawStart = !before.onTheWay || !canBeAtTheEnd(now, nowMs)
            trueLeft = null
        }

        /**
         * Whether the rider can be at the end of the route [way] when it comes back after a place
         * on the way: they had left its start and had the time to ride there, or nobody knows how
         * far it was.
         */
        private fun canBeAtTheEnd(way: NavSnapshot, nowMs: Long): Boolean {
            val left = trueLeft ?: return true
            val hadLeftTheStart = (way.routeDistanceM ?: 0.0) - left.m > FAR_FROM_END
            return hadLeftTheStart && left.way.leadsWhere(way) && left.canBeRidden(left.m, nowMs)
        }

        /** A ride starts. On a route that was ridden to its end, the rider is at its start. */
        fun rideStarted() {
            if ((trueLeft?.m ?: return) > FAR_FROM_END) return
            trueLeft = null
            sawStart = true
        }

        /** The next [sample] of the Karoo, [cleaned], at [nowMs] and [rideM] of the ride. */
        fun take(
            sample: StreamSample,
            nav: NavSnapshot,
            nowMs: Long,
            rideM: Double?,
        ): StreamSample {
            val number = (sample as? StreamSample.Streaming)?.values?.get(source.fieldId)
            val wasInGap = inGap
            val isOld = start.take(sample, nav)
            if (number == null) {
                first = null
                return sample
            }
            if (isOld) return cleaned(sample)
            val left = believed(number, nav, nowMs, rideM)
            made = left.takeIf { it != number }
            if (wasInGap) first = left
            // While it can still be one of the navigation before, nothing goes on from it.
            if (nav.kind == NavKind.ROUTE && !starting) {
                trueLeft = TrueLeft(nav, left, nowMs, rideM)
            }
            if (made == null) return sample
            return StreamSample.Streaming(sample.values + (source.fieldId to left))
        }

        /**
         * [number], or what is really left when it says the end of the route and cannot be true.
         * The last metres are none either after such an end: a rider who moves about at the start
         * of a loop is on its last street too.
         */
        private fun believed(
            number: Double,
            nav: NavSnapshot,
            nowMs: Long,
            rideM: Double?,
        ): Double {
            val routeM = nav.routeDistanceM
            val endM = if (made == null) AT_END else FAR_FROM_END
            if (nav.kind != NavKind.ROUTE || routeM == null || number > endM) return number
            val before = trueLeft?.takeIf { it.way.leadsWhere(nav) }
            val left = before?.at(rideM) ?: routeM.takeIf { sawStart } ?: return number
            val isTooFast = before?.canBeRidden(left, nowMs) != true
            return if (left > FAR_FROM_END && isTooFast) left else number
        }

        /** [sample], or a point without the number when that is of the navigation before. */
        fun cleaned(sample: StreamSample): StreamSample {
            if (sample !is StreamSample.Streaming) return sample
            val number = sample.values[source.fieldId]
            if (number == null || !start.isOld(number) && number != oldMade) return sample
            return StreamSample.Streaming(sample.values - source.fieldId)
        }
    }

    private companion object {
        val NOT_YET = Reading.NoData(Why.NOT_YET)
        val NO_LAP_YET = Reading.NoData(Why.NO_LAP_YET)
        val NO_ROUTE = Reading.NoData(Why.NO_ROUTE)
        val NO_KEY = Reading.NoData(Why.NO_KEY)

        /** A point without the number that is asked for. */
        val NO_NUMBER = StreamSample.Streaming(emptyMap())

        /** Under this an arrival time counts as the same one, in the raw unit of a clock value. */
        const val STEADY_MS = 5_000.0

        /** By this much a time that is left rises, in the raw unit of a duration, or it stays. */
        const val STEADY_LEFT_MS = 2_000.0

        /**
         * How far a distance goes on from the navigation before, in m as it comes: more than the
         * rider rides until the Karoo works out the new way.
         */
        const val OLD_WAY = 200.0

        /** With no more than this left, in m, the Karoo says that the rider is at the end. */
        const val AT_END = 50.0

        /** With more than this left, in m, the end does not come from one moment to the next. */
        const val FAR_FROM_END = 1_000.0

        /** Faster than anybody rides or drives along a route. */
        const val FASTEST_M_PER_S = 40.0

        /**
         * How long a value goes on while a part of its inputs is late, in ms: twice the longest
         * time that the profile of a new way came after its distance.
         */
        const val LATE_MS = 10_000L

        /** The values of the way from the rider to its end. */
        val WAY_VALUES = setOf(
            ValueIds.DISTANCE_TO_DESTINATION, ValueIds.TIME_TO_DESTINATION,
            ValueIds.TIME_OF_ARRIVAL, ValueIds.ELEVATION_REMAINING, ValueIds.DESCENT_REMAINING,
        )

        /** Those that count down in a gap by the metres ridden. */
        val WAY_COUNTDOWNS = setOf(ValueIds.DISTANCE_TO_DESTINATION, ValueIds.TIME_TO_DESTINATION)

        /** The values that count down to an event of the sun. */
        val SUN_COUNTDOWNS = setOf(ValueIds.TIME_TO_SUNRISE, ValueIds.TIME_TO_SUNSET)

        /** How often a sun countdown is made again while its stream is silent. */
        const val COUNT_MS = 1_000L

        /**
         * How old a number may be that a sun countdown goes on from. The silence lasts an hour, but
         * no field may have shown the value for long before it. A sunset moves by a few minutes
         * from one day to the next, so an old number is still good for that.
         */
        const val COUNTED_FOR_MS = 12 * 3_600_000L

        /** How long a new side, or another way, waits for the other reading of its moment. */
        const val SETTLE_MS = 100L
        const val MS_PER_S = 1_000

        /** How long a reading outlives its last collector: as long as its streams stay open. */
        const val KEEP_AFTER_MS = StreamHub.STOP_AFTER_MS

        fun Reading.hadNumber(): Boolean =
            this is Reading.Live || this is Reading.Held || this is Reading.Stopped
    }
}

package com.alex.karoo.doppio.app.debug

import android.content.Context
import android.os.SystemClock
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import com.alex.karoo.doppio.app.core.values.ZoneLimits
import com.alex.karoo.doppio.app.karoo.EventKind
import com.alex.karoo.doppio.app.karoo.KarooPort
import com.alex.karoo.doppio.app.karoo.PortEvent
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * A [KarooPort] for the emulator, where no Karoo service exists: it replays [trace], the asset
 * `demo-trace.jsonl`, in a loop. [connect] reports a connection at once. Each consumer gets its
 * stream's or its kind's state of the moment, then follows the trace in time, on the feed's own
 * scope. [remove] stops one consumer, [disconnect] all of them, silently.
 *
 * Every consumer follows one clock, which starts at the first [connect]: two streams stay in step.
 */
class DemoFeed(private val trace: DemoTrace, private val now: () -> Long) : KarooPort {
    constructor(context: Context) : this(
        DemoTrace.parse(
            context.assets.open(DemoTrace.ASSET).bufferedReader().use { it.readText() },
        ),
        SystemClock::elapsedRealtime,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val consumers = ConcurrentHashMap<String, Job>()
    private val ids = AtomicInteger()

    @Volatile private var startMs: Long? = null

    override fun connect(onState: (Boolean) -> Unit) {
        if (startMs == null) startMs = now()
        onState(true)
    }

    override fun disconnect() {
        consumers.clear()
        scope.coroutineContext[Job]?.cancelChildren()
    }

    override fun stream(
        typeId: String,
        onSample: (StreamSample) -> Unit,
        onEnd: (String?) -> Unit,
    ): String = replay(trace.lines.filter { it is DemoTrace.Line.Sample && it.typeId == typeId }) {
        onSample((it as DemoTrace.Line.Sample).sample)
    }

    override fun events(
        kind: EventKind,
        onEvent: (PortEvent) -> Unit,
        onEnd: (String?) -> Unit,
    ): String = replay(trace.lines.filter { it is DemoTrace.Line.Event && it.kind == kind }) {
        onEvent((it as DemoTrace.Line.Event).event)
    }

    override fun remove(consumerId: String) {
        consumers.remove(consumerId)?.cancel()
    }

    /**
     * Hands [mine] to [emit] in time, in a loop of the trace's period: first the line that holds
     * at this moment, the last one before it, then each line when its time comes.
     */
    private fun replay(mine: List<DemoTrace.Line>, emit: (DemoTrace.Line) -> Unit): String {
        val id = "demo-${ids.incrementAndGet()}"
        if (mine.isEmpty()) return id
        val period = trace.periodMs
        consumers[id] = scope.launch {
            val start = startMs ?: now().also { startMs = it }
            val elapsed = now() - start
            var cycle = elapsed / period
            val at = elapsed % period
            val current = mine.lastOrNull { it.t <= at } ?: mine.last().takeIf { cycle > 0 }
            current?.let(emit)
            var next = mine.indexOfFirst { it.t > at }.let { if (it < 0) mine.size else it }
            while (true) {
                if (next == mine.size) {
                    next = 0
                    cycle++
                }
                val line = mine[next++]
                delay(start + cycle * period + line.t - now())
                emit(line)
            }
        }
        return id
    }
}

/**
 * A synthetic ride, one JSON object per line, sorted by `t`: the time in ms from the start of the
 * trace. The trace ends at the line `{"t":N,"end":true}` and starts again: N is its period.
 *
 * - A stream sample: `"type"`, the Karoo's type id, and either `"values"`, its points by field
 *   id in the Karoo's own units (an empty object is a point without the key), or `"state"`:
 *   `Searching`, `Idle` or `NotAvailable`.
 * - An event: `"event"` `RIDE` with `"phase"` (`IDLE`, `RECORDING`, `PAUSED`); `PROFILE` with
 *   `"distance"` and `"elevation"` (`METRIC`, `IMPERIAL`), `"hrZones"` and `"powerZones"`, each
 *   zone as its lowest and its highest number; `NAV` with `"kind"` `IDLE` (no route).
 *
 * Every number is made up, those of the zones too. The zone streams send what the Karoo would for
 * the number beside them and these zones (`ZoneRule`).
 */
class DemoTrace(val lines: List<Line>, val periodMs: Long) {
    sealed interface Line {
        val t: Long

        data class Sample(override val t: Long, val typeId: String, val sample: StreamSample) :
            Line

        data class Event(override val t: Long, val kind: EventKind, val event: PortEvent) : Line
    }

    companion object {
        const val ASSET = "demo-trace.jsonl"

        /** Throws [IllegalArgumentException] on a line it cannot read: the trace is ours. */
        fun parse(text: String): DemoTrace {
            val lines = ArrayList<Line>()
            var period: Long? = null
            text.lineSequence().filter { it.isNotBlank() }.forEachIndexed { i, raw ->
                val o = runCatching { Json.parseToJsonElement(raw).jsonObject }
                    .getOrElse { throw IllegalArgumentException("line ${i + 1}: not an object") }
                val t = o.long("t")
                require(period == null) { "line ${i + 1}: after the end" }
                require(lines.isEmpty() || t >= lines.last().t) { "line ${i + 1}: out of order" }
                when {
                    o["end"]?.jsonPrimitive?.boolean == true -> period = t
                    o["type"] != null -> lines += Line.Sample(t, o.text("type"), sample(o, i))
                    o["event"] != null -> lines += event(t, o, i)
                    else -> throw IllegalArgumentException("line ${i + 1}: no type, event or end")
                }
            }
            val end = requireNotNull(period) { "no end line" }
            require(end > 0) { "an empty period" }
            return DemoTrace(lines, end)
        }

        private fun sample(o: JsonObject, i: Int): StreamSample {
            o["values"]?.let { values ->
                return StreamSample.Streaming(
                    values.jsonObject.mapValues { (_, v) -> v.jsonPrimitive.double },
                )
            }
            return when (val state = o.text("state")) {
                "Searching" -> StreamSample.Searching
                "Idle" -> StreamSample.Idle
                "NotAvailable" -> StreamSample.NotAvailable
                else -> throw IllegalArgumentException("line ${i + 1}: state $state")
            }
        }

        private fun event(t: Long, o: JsonObject, i: Int): Line.Event =
            when (val kind = o.text("event")) {
                "RIDE" -> {
                    val phase = RidePhase.valueOf(o.text("phase"))
                    Line.Event(t, EventKind.RIDE, PortEvent.Ride(phase))
                }
                "PROFILE" -> {
                    val units = UnitPrefs(
                        UnitSystem.valueOf(o.text("distance")),
                        UnitSystem.valueOf(o.text("elevation")),
                    )
                    val limits = ZoneLimits(o.zones("hrZones"), o.zones("powerZones"))
                    val zones = ZoneCounts(limits.hr.size, limits.power.size)
                    val profile = ProfileSnapshot(units, zones, limits)
                    Line.Event(t, EventKind.PROFILE, PortEvent.Profile(profile))
                }
                "NAV" -> {
                    require(o.text("kind") == "IDLE") { "line ${i + 1}: only an IDLE navigation" }
                    val idle = NavSnapshot(NavKind.IDLE, null, false, emptyList())
                    Line.Event(t, EventKind.NAV, PortEvent.Nav(idle))
                }
                else -> throw IllegalArgumentException("line ${i + 1}: event $kind")
            }

        private fun JsonObject.text(key: String): String =
            requireNotNull((get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content) {
                "no text $key"
            }

        private fun JsonObject.long(key: String): Long = getValue(key).jsonPrimitive.long

        private fun JsonObject.zones(key: String): List<IntRange> =
            getValue(key).jsonArray.map { zone ->
                val (min, max) = zone.jsonArray.map { it.jsonPrimitive.int }
                min..max
            }
    }
}

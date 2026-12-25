package com.alex.karoo.doppio.app.probe

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.models.ActiveRidePage
import io.hammerhead.karooext.models.OnStreamState
import io.hammerhead.karooext.models.RideState
import io.hammerhead.karooext.models.StreamState

/**
 * The Karoo's own streams, logged while the extension service runs, the activity in the
 * background: every stream of an offered catalogue value (S8, S14), the ride state (S14) and the
 * active ride page (S6).
 *
 * A stream's line is written when its state or its values change; `same=n` on that line counts
 * the identical points before it, so every change keeps its time. Field keys that carry a
 * position are dropped, and the point's source id is never written: no position and no serial
 * number reach the log.
 */
class ProbeStreams(private val karoo: KarooSystemService) {
    private val consumers = mutableListOf<String>()
    private val last = HashMap<String, String>()
    private val same = HashMap<String, Int>()

    fun start() {
        consumers += karoo.addConsumer<RideState>(
            onError = { ProbeLog.w("ride", "error $it") },
            onComplete = { ProbeLog.w("ride", "complete") },
        ) { ProbeLog.i("ride", "state=${ride(it)}") }
        consumers += karoo.addConsumer<ActiveRidePage>(
            onError = { ProbeLog.w("page", "error $it") },
            onComplete = { ProbeLog.w("page", "complete") },
        ) { ProbeLog.i("page", page(it.page)) }
        val types = streamTypes()
        for (type in types) {
            consumers += karoo.addConsumer<OnStreamState>(
                OnStreamState.StartStreaming(type),
                onError = { ProbeLog.w("stream", "error type=${short(type)} $it") },
                onComplete = { ProbeLog.w("stream", "complete type=${short(type)}") },
            ) { onState(type, it.state) }
        }
        ProbeLog.i(
            "stream",
            "subscribed types=${types.size} ${types.joinToString(",", transform = ::short)}",
        )
    }

    fun stop() {
        consumers.forEach(karoo::removeConsumer)
        consumers.clear()
        ProbeLog.i("stream", "stopped")
    }

    @Synchronized
    private fun onState(type: String, state: StreamState) {
        val text = state(state)
        if (last[type] == text) {
            same[type] = (same[type] ?: 0) + 1
            return
        }
        val repeats = same.remove(type) ?: 0
        last[type] = text
        ProbeLog.i("stream", "type=${short(type)} same=$repeats $text")
    }

    private fun state(state: StreamState): String = when (state) {
        is StreamState.Streaming -> {
            val values = state.dataPoint.values
            val kept = values.filterKeys { key -> POSITION.none { it in key } }
            val dropped = if (kept.size < values.size) " dropped=${values.size - kept.size}" else ""
            "state=Streaming n=${values.size}$dropped " +
                kept.entries.sortedBy { it.key }
                    .joinToString(" ") { "${short(it.key)}=${it.value}" }
        }
        StreamState.Searching -> "state=Searching"
        StreamState.NotAvailable -> "state=NotAvailable"
        StreamState.Idle -> "state=Idle"
    }

    private fun ride(state: RideState): String = when (state) {
        RideState.Idle -> "Idle"
        RideState.Recording -> "Recording"
        is RideState.Paused -> "Paused auto=${state.auto}"
    }

    private fun page(page: io.hammerhead.karooext.models.RideProfile.Page): String =
        "map=${page.mapPage} fields=${page.elements.size} " + page.elements.joinToString(" ") {
            "${short(it.dataTypeId)}@${it.gridSize.first}x${it.gridSize.second}"
        }

    companion object {
        /** Parts of a field key that mark a position. */
        private val POSITION = listOf("LATITUDE", "LONGITUDE")

        /** The SDK type ids of every offered catalogue value with a stream, in catalogue order. */
        fun streamTypes(): List<String> = ValueTableGen.rows.filter { it.offered }.mapNotNull {
            when (val source = it.source) {
                is SourceDef.Stream -> source.typeId
                is SourceDef.StreamPair -> source.typeId
                is SourceDef.ZoneStream -> source.typeId
                is SourceDef.Derived, is SourceDef.Auto -> null
            }
        }.distinct()

        /** `TYPE_HR_ZONE_ID` as `HR_ZONE`, `FIELD_SPEED_ID` as `SPEED`. */
        fun short(id: String): String =
            id.removePrefix("TYPE_").removePrefix("FIELD_").removeSuffix("_ID")
    }
}

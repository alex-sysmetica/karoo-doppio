package com.alex.karoo.doppio.app.karoo

import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.ride.Counter
import com.alex.karoo.doppio.app.ride.RideLog
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The streams of one connection: one consumer per stream type, however many collect it. It
 * lives inside [LiveKarooLink] and has no caller of its own.
 *
 * - A stream closes [STOP_AFTER_MS] after its last collector left, and a new collector gets the
 *   last sample at once. Once closed it keeps no sample: a later collector waits for a new one.
 * - At an end or an error the stream emits [StreamSample.Lost] and subscribes again on the
 *   [Resubscribe] schedule, each time counted as [Counter.RESUBSCRIBE]. So a value never shows a
 *   number of a stream that has ended.
 * - When the Karoo's service goes away ([lost]), every open stream emits [StreamSample.Lost] and
 *   keeps its consumer: that has not ended, and hears again once the service is back.
 *
 * The debug log has each change of what a stream sends, but for the types in [untold], each with
 * the keys it is known to send.
 *
 * [scope] is the connection's: when it ends, every consumer goes. [lock] is the connection's
 * too: a consumer is added under it, so none is added after the connection was dropped.
 */
internal class StreamHub(
    private val port: KarooPort,
    private val scope: CoroutineScope,
    private val log: RideLog,
    private val lock: Any,
    private val untold: Map<String, Set<String>>,
) {
    private val streams = ConcurrentHashMap<String, Flow<StreamSample>>()

    /** What tells each open stream that the Karoo's service went away. */
    private val open = ConcurrentHashMap.newKeySet<() -> Unit>()

    /**
     * The Karoo's service went away. Returns with the word in each stream, so a sample that comes
     * once it is back is never before it.
     */
    fun lost() = open.forEach { it() }

    fun stream(typeId: String): Flow<StreamSample> = streams.getOrPut(typeId) {
        samples(typeId).shareIn(
            scope,
            SharingStarted.WhileSubscribed(STOP_AFTER_MS, replayExpirationMillis = 0),
            replay = 1,
        )
    }

    /** The samples of one consumer after another, with [StreamSample.Lost] between two. */
    private fun samples(typeId: String): Flow<StreamSample> = channelFlow {
        val trace = StreamTrace(log, typeId, untold[typeId])
        val lost = {
            trySend(StreamSample.Lost)
            trace.lost()
        }
        open += lost
        try {
            consume(typeId, trace)
        } finally {
            open -= lost
        }
    }.conflate()

    private suspend fun ProducerScope<StreamSample>.consume(typeId: String, trace: StreamTrace) {
        var ends = 0
        while (true) {
            val ended = CompletableDeferred<Unit>()
            val consumer = synchronized(lock) {
                if (!scope.isActive) return
                // Binder threads: hand the sample over and return. A consumer that cannot be
                // added counts as one that ended at once.
                log.guard("stream.add type=$typeId") {
                    port.stream(
                        typeId,
                        // The sample first: the log must not keep a field waiting.
                        onSample = {
                            trySend(it)
                            trace.sample(it)
                        },
                        onEnd = {
                            trace.lastWord = it
                            ended.complete(Unit)
                        },
                    )
                }
            }
            if (consumer != null) {
                trace.added()
                try {
                    // A consumer that lived through the longest wait starts the schedule again.
                    if (withTimeoutOrNull(Resubscribe.CALM_MS) { ended.await() } == null) {
                        ends = 0
                        ended.await()
                    }
                } finally {
                    // An ended consumer is gone already; one that is closed is removed here.
                    if (!ended.isCompleted) log.guard("stream.remove type=$typeId") {
                        port.remove(consumer)
                        trace.removed()
                    }
                }
            }
            trace.ended(Resubscribe.waitMs(ends))
            send(StreamSample.Lost)
            delay(Resubscribe.waitMs(ends++))
            log.count(null, Counter.RESUBSCRIBE)
        }
    }

    companion object {
        /** How long a stream stays open after its last collector left. */
        const val STOP_AFTER_MS = 5_000L
    }
}

/**
 * The lines of the stream [typeId] in the debug log: when it is added and removed, each change of
 * what it says, and its end. Of the numbers it writes the keys alone, never a value: a value is
 * read by its key, and one the Karoo does not send is a value no field ever shows (KE-87).
 *
 * With [untold] what the stream says stays out, as the moment it changes would tell too much. Those
 * are the keys it is known to send: only a point with another one is written. That the stream says
 * nothing is not in the log then.
 *
 * Binder threads call [sample], one after another, and the main thread [lost]; the stream's own
 * coroutine calls the rest.
 */
private class StreamTrace(
    private val log: RideLog,
    private val typeId: String,
    private val untold: Set<String>?,
) {
    /** What the Karoo said at the last end. */
    @Volatile var lastWord: String? = null

    @Volatile private var last: Any? = null
    @Volatile private var told = 0

    fun added() {
        log.d { "stream.add $typeId" }
    }

    fun sample(sample: StreamSample) {
        val recording = log.recording
        if (recording == 0 || untold != null && isKnown(sample, untold)) return
        val said = if (sample is StreamSample.Streaming) sample.values.keys.toSet() else sample
        if (said == last && recording == told) return
        last = said
        told = recording
        log.d {
            if (sample is StreamSample.Streaming) {
                "stream $typeId Streaming keys=${sample.values.keys.sorted()}"
            } else {
                "stream $typeId $sample"
            }
        }
    }

    private fun isKnown(sample: StreamSample, keys: Set<String>): Boolean =
        sample !is StreamSample.Streaming || keys.containsAll(sample.values.keys)

    /** The next sample is written, also when it says what the last one said. */
    fun lost() {
        last = null
        log.d { "stream.lost $typeId" }
    }

    fun removed() {
        last = null
        log.d { "stream.remove $typeId" }
    }

    fun ended(waitMs: Long) {
        last = null
        val word = lastWord
        lastWord = null
        log.d { "stream.end $typeId msg=${word?.take(WORD)?.replace('\n', ' ')} again=$waitMs" }
    }

    private companion object {
        /** The Karoo's word can be any text: this much of it. */
        const val WORD = 120
    }
}

/**
 * Runs one call of the port. The Karoo's service can fail a call, for example when it has just
 * died: the failure is logged as [what] and the answer is `null`, so the caller goes on as after
 * an end. A cancellation goes through.
 */
internal inline fun <T> RideLog.guard(what: String, call: () -> T): T? = try {
    call()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Exception) {
    e(what, failure)
    null
}

/** When a consumer that ended is added again: after 1 s, 2 s, 5 s, then every 30 s. */
internal object Resubscribe {
    private val WAITS_MS = longArrayOf(1_000, 2_000, 5_000, 30_000)

    /** A consumer that lived this long without an end starts the schedule again. */
    val CALM_MS = WAITS_MS.last()

    /** The wait before the next subscribe, after [ends] ends in a row. */
    fun waitMs(ends: Int): Long = WAITS_MS[ends.coerceAtMost(WAITS_MS.lastIndex)]
}

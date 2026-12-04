package com.alex.karoo.doppio.app.karoo

import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.ride.Counter
import com.alex.karoo.doppio.app.ride.RideLog
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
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
 * - At an end or an error the stream emits [StreamSample.Idle] and subscribes again on the
 *   [Resubscribe] schedule, each time counted as [Counter.RESUBSCRIBE]. So a value never shows a
 *   number of a stream that has ended.
 *
 * [scope] is the connection's: when it ends, every consumer goes. [lock] is the connection's
 * too: a consumer is added under it, so none is added after the connection was dropped.
 */
internal class StreamHub(
    private val port: KarooPort,
    private val scope: CoroutineScope,
    private val log: RideLog,
    private val lock: Any,
) {
    private val streams = ConcurrentHashMap<String, Flow<StreamSample>>()

    fun stream(typeId: String): Flow<StreamSample> = streams.getOrPut(typeId) {
        samples(typeId).shareIn(
            scope,
            SharingStarted.WhileSubscribed(STOP_AFTER_MS, replayExpirationMillis = 0),
            replay = 1,
        )
    }

    /** The samples of one consumer after another, with [StreamSample.Idle] between two. */
    private fun samples(typeId: String): Flow<StreamSample> = channelFlow {
        var ends = 0
        while (true) {
            val ended = CompletableDeferred<Unit>()
            val consumer = synchronized(lock) {
                if (!scope.isActive) return@channelFlow
                // Binder threads: hand the sample over and return. A consumer that cannot be
                // added counts as one that ended at once.
                log.guard("stream.add type=$typeId") {
                    port.stream(
                        typeId,
                        onSample = { trySend(it) },
                        onEnd = { ended.complete(Unit) },
                    )
                }
            }
            if (consumer != null) {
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
                    }
                }
            }
            send(StreamSample.Idle)
            delay(Resubscribe.waitMs(ends++))
            log.count(null, Counter.RESUBSCRIBE)
        }
    }.conflate()

    companion object {
        /** How long a stream stays open after its last collector left. */
        const val STOP_AFTER_MS = 5_000L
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

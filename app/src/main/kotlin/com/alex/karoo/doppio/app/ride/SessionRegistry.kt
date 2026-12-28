package com.alex.karoo.doppio.app.ride

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * Every running [FieldSession] of one extension service, so the service can close them all when
 * it stops. The SDK never cancels a view when the service dies: a loop nobody closes keeps
 * running in the process.
 *
 * Sessions are never keyed by their data type: one Blend can be placed many times, and the SDK
 * replaces a view with the same host id without cancelling the old one.
 *
 * Sessions start in [scope]. A session that closes, whoever closes it, leaves through [remove].
 */
class SessionRegistry(private val maxPreviews: Int = MAX_PREVIEWS) {
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val sessions = ConcurrentHashMap.newKeySet<FieldSession>()

    /** The page editor's live sessions, oldest first. Guarded by itself. */
    private val previews = ArrayDeque<FieldSession>()

    /**
     * Adds [session]. A [preview] lives until the Karoo stops its view; should a view be replaced
     * without a stop, the oldest preview beyond [maxPreviews] closes: its tile keeps its last
     * frame and stops following the style.
     */
    fun add(session: FieldSession, preview: Boolean = false) {
        sessions.add(session)
        if (!preview) return
        val oldest = synchronized(previews) {
            previews.addLast(session)
            if (previews.size > maxPreviews) previews.removeFirst() else null
        }
        oldest?.close(End.PREVIEW_CAP)
    }

    fun remove(session: FieldSession) {
        sessions.remove(session)
        synchronized(previews) { previews.remove(session) }
    }

    /** Closes every session, then cancels [scope]: nothing started here runs on. */
    fun closeAll() {
        sessions.toList().forEach { it.close(End.SERVICE) }
        scope.cancel()
    }
}

/**
 * The page editor's live previews kept at once: a data page holds a few fields and the field
 * picker shows one tile per Blend and per specialty field, twenty.
 */
const val MAX_PREVIEWS = 32

/**
 * For a job of the service's own in [SessionRegistry.scope]: a failure nothing else caught is
 * written to [log] as `E ride.uncaught`, never thrown at the process, which hosts every field.
 */
internal fun uncaught(log: RideLog): CoroutineExceptionHandler =
    CoroutineExceptionHandler { _, t -> log.e("ride.uncaught", t) }

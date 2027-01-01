package com.alex.karoo.doppio.app.capture

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * How long [CaptureService] stays once the rider's yes or a capture has started it (KE-232). It
 * reads nothing between two captures, but its notification stays with it, and Android cannot put
 * Doppio aside.
 *
 * - In a ride it stays to the ride's end, so that each further tap captures at once.
 * - With no ride on, as before a start or after an end, it stays [AFTER_MS] after the yes or the
 *   last capture.
 * - A capture that runs is never cut short.
 *
 * [end] ends the service, if it is up. Main thread only, as [scope] is.
 */
class ServiceStay(private val scope: CoroutineScope, private val end: () -> Unit) {
    private var riding = false
    private var captures = 0
    private var due: Job? = null

    /** A ride began, or runs already; or it ended, or the Karoo needs Doppio's fields no more. */
    fun ride(on: Boolean) {
        riding = on
        if (on) {
            due?.cancel()
        } else if (captures == 0) {
            due?.cancel()
            end()
        }
    }

    /** The rider said yes, or a capture was asked for. */
    fun began() {
        captures++
        due?.cancel()
    }

    /** One that [began] is over, saved or not. */
    fun ended() {
        if (--captures > 0 || riding) return
        due = scope.launch {
            delay(AFTER_MS)
            end()
        }
    }

    companion object {
        const val AFTER_MS = 60_000L
    }
}

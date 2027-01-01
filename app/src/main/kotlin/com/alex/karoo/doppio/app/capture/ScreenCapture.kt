package com.alex.karoo.doppio.app.capture

import com.alex.karoo.doppio.app.core.field.CaptureSigns
import com.alex.karoo.doppio.app.core.field.TapSign
import com.alex.karoo.doppio.app.core.model.VideoLength
import com.alex.karoo.doppio.app.ride.RideLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What a tap captures: a picture of the Karoo's screen, or a video of it. */
enum class CaptureKind { SCREENSHOT, VIDEO }

/**
 * What a tap on a field asks for (KE-216). [seconds]: how long a video records, one of
 * [VideoLength]; 0 for a screenshot. [beep]: whether the Karoo beeps for it.
 */
data class CaptureRequest(val kind: CaptureKind, val seconds: Int, val beep: Boolean) {
    /** Tells the pending intent of this request from every other's: their extras do not. */
    val requestCode: Int
        get() = (seconds * CaptureKind.entries.size + kind.ordinal) * 2 + if (beep) 1 else 0

    companion object {
        fun screenshot(beep: Boolean) = CaptureRequest(CaptureKind.SCREENSHOT, 0, beep)

        fun video(seconds: Int, beep: Boolean) = CaptureRequest(CaptureKind.VIDEO, seconds, beep)
    }
}

/**
 * What the ride fields read of the captures. [direct]: a tap may capture at once; without it the
 * tap has to open a page of Doppio's, which asks the rider first or, once they have said yes, only
 * lets the capture start.
 */
data class CaptureState(val direct: Boolean = false, val signs: CaptureSigns = CaptureSigns())

/** How a capture ended. [NOT_ALLOWED]: Android did not let it start. */
enum class Grab { SAVED, NOT_ALLOWED, FAILED }

/** The Karoo's screen as a picture or a video in its storage. Called on the main thread. */
interface ScreenGrabber {
    /** [CaptureState.direct]. */
    val direct: StateFlow<Boolean>

    /** The rider's yes is good for one capture only, as Android has it from 14 on. */
    val asksEachTime: Boolean

    /** Gets ready while Doppio can be seen, and captures nothing: the next tap does so at once. */
    suspend fun prepare()

    /** [settleMs]: how long to wait until the page that asked the rider is off the screen. */
    suspend fun picture(settleMs: Long): Grab

    /** Records from [started], which it calls once, until [untilStop] returns. */
    suspend fun video(
        settleMs: Long,
        started: () -> Unit,
        untilStop: suspend () -> Unit,
    ): Grab
}

/** When the Karoo beeps for a capture. */
enum class CaptureSound { START, SAVED }

/**
 * The captures of the Karoo's screen (KE-216): one screenshot and one video at a time. A tap for a
 * video while one is recorded stops and saves it, whichever field it came from. [state] holds what
 * the fields show meanwhile: the red dot, a second on and a second off, which is as often as the
 * Karoo draws a field again, and for two seconds the tick of a capture that is saved.
 *
 * While the rider's last answer to Android's question is no ([declined]), the fields show a warning
 * in place of their icon, until they allow it. Nothing else is told to the rider about a capture
 * that failed: no beep, no tick, a line in the log.
 *
 * [scope] is the main thread's, and [tap] is called there. [kept] runs after each capture that is
 * saved: there is one more to show (KE-238).
 */
class ScreenCapture(
    private val grabber: ScreenGrabber,
    private val scope: CoroutineScope,
    declined: StateFlow<Boolean>,
    private val kept: () -> Unit = {},
    private val sound: (CaptureSound) -> Unit,
    private val log: RideLog,
) {
    private val signs = MutableStateFlow(CaptureSigns())

    val state: StateFlow<CaptureState> =
        combine(grabber.direct, signs, declined) { direct, now, no ->
            CaptureState(direct, if (no) NOT_ALLOWED else now)
        }.stateIn(scope, SharingStarted.Eagerly, CaptureState())

    /** Completed by the tap that stops the video. `null`: none is recorded. */
    private var stop: CompletableDeferred<Unit>? = null
    private var shooting = false
    private val ticks = HashMap<CaptureKind, Job>()

    /**
     * The rider has just said yes to Android's question, which a tap for [request] opened, or the
     * app did without one. That tap only asked: nothing is captured, and the next one captures
     * (KE-232). Where each capture needs a yes of its own, this one is for the capture asked for.
     */
    fun allowed(request: CaptureRequest?, settleMs: Long) {
        when {
            request == null -> Unit
            grabber.asksEachTime -> tap(request, settleMs)
            else -> scope.launch { grabber.prepare() }
        }
    }

    /** [settleMs]: as [ScreenGrabber.picture]'s. */
    fun tap(request: CaptureRequest, settleMs: Long = 0) {
        when (request.kind) {
            CaptureKind.SCREENSHOT -> if (!shooting) shoot(request, settleMs)
            CaptureKind.VIDEO -> stop?.complete(Unit) ?: record(request, settleMs)
        }
    }

    private fun shoot(request: CaptureRequest, settleMs: Long) {
        shooting = true
        scope.launch {
            val grab = try {
                grabber.picture(settleMs)
            } finally {
                shooting = false
            }
            ended(request, grab)
        }
    }

    private fun record(request: CaptureRequest, settleMs: Long) {
        val asked = CompletableDeferred<Unit>()
        stop = asked
        ticks.remove(request.kind)?.cancel()
        sign(request.kind, TapSign.NONE)
        scope.launch {
            var blink: Job? = null
            val grab = try {
                grabber.video(
                    settleMs,
                    started = {
                        blink = launch { blink() }
                        if (request.beep) sound(CaptureSound.START)
                    },
                    untilStop = {
                        delay(LEAST_MS)
                        withTimeoutOrNull(request.seconds * 1_000L - LEAST_MS) { asked.await() }
                    },
                )
            } finally {
                blink?.cancel()
                sign(request.kind, TapSign.NONE)
                stop = null
            }
            ended(request, grab)
        }
    }

    private suspend fun blink() {
        while (true) {
            sign(CaptureKind.VIDEO, TapSign.DOT)
            delay(BLINK_MS)
            sign(CaptureKind.VIDEO, TapSign.NONE)
            delay(BLINK_MS)
        }
    }

    private fun ended(request: CaptureRequest, grab: Grab) {
        val kind = request.kind
        if (grab != Grab.SAVED) {
            log.w("capture.lost kind=$kind $grab")
            return
        }
        log.i("capture.saved kind=$kind")
        kept()
        if (request.beep) sound(CaptureSound.SAVED)
        ticks[kind]?.cancel()
        ticks[kind] = scope.launch {
            sign(kind, TapSign.DONE)
            delay(TICK_MS)
            sign(kind, TapSign.NONE)
        }
    }

    private fun sign(kind: CaptureKind, sign: TapSign) = signs.update {
        when (kind) {
            CaptureKind.SCREENSHOT -> it.copy(camera = sign)
            CaptureKind.VIDEO -> it.copy(video = sign)
        }
    }

    private companion object {
        val NOT_ALLOWED = CaptureSigns(TapSign.WARNING, TapSign.WARNING)
        const val BLINK_MS = 1_000L
        const val TICK_MS = 2_000L

        /** A video is this long at least: one without a picture in it cannot be saved. */
        const val LEAST_MS = 1_000L
    }
}

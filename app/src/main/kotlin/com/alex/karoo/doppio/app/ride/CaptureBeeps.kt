package com.alex.karoo.doppio.app.ride

import android.os.RemoteException
import com.alex.karoo.doppio.app.capture.CaptureSound
import io.hammerhead.karooext.models.KarooEffect
import io.hammerhead.karooext.models.PlayBeepPattern

/** The beeps of a capture on the Karoo's beeper: one as a video starts, two when it is saved. */
object CaptureBeeps {
    private val START = PlayBeepPattern(listOf(PlayBeepPattern.Tone(2_400, 120)))
    private val SAVED = PlayBeepPattern(
        listOf(PlayBeepPattern.Tone(2_000, 80), PlayBeepPattern.Tone(2_800, 120)),
    )

    fun pattern(sound: CaptureSound): PlayBeepPattern = when (sound) {
        CaptureSound.START -> START
        CaptureSound.SAVED -> SAVED
    }

    /** Sends the beep once with [dispatch]. One that cannot go out is logged and lost. */
    fun play(sound: CaptureSound, dispatch: (KarooEffect) -> Boolean, log: RideLog) {
        try {
            if (!dispatch(pattern(sound))) log.w("beep.lost: no connection")
        } catch (e: RemoteException) {
            log.w("beep.lost: ${e.javaClass.simpleName}")
        }
    }
}

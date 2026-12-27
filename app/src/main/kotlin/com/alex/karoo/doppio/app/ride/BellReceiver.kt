package com.alex.karoo.doppio.app.ride

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.RemoteException
import com.alex.karoo.doppio.app.DoppioApp
import com.alex.karoo.doppio.app.core.model.BellVolume
import com.alex.karoo.doppio.app.karoo.SdkKarooPort
import io.hammerhead.karooext.models.KarooEffect
import io.hammerhead.karooext.models.PlayBeepPattern

/**
 * A tap on a ride field whose On tap is Ring the bell (KE-167): the Karoo sends the field's
 * pending intent here, with the Blend's Bell volume in [EXTRA_VOLUME]. The bell goes out over the
 * connection the extension service holds while its fields are on a page.
 */
class BellReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val graph = (context.applicationContext as DoppioApp).graph
        val port = graph.port as? SdkKarooPort ?: return
        val volume = intent?.getIntExtra(EXTRA_VOLUME, BellVolume.DEFAULT) ?: BellVolume.DEFAULT
        Bell.ring(volume, port.service::dispatch, graph.log)
    }

    companion object {
        /** The bell's step of [BellVolume], as an int extra. */
        const val EXTRA_VOLUME = "doppio.volume"
    }
}

/**
 * The bell a tap rings on the Karoo's beeper, in the eight steps of [BellVolume] (KE-196): a chime,
 * the three notes of a major chord going up, the last one long.
 *
 * The beeper has no volume, and a tone is a pitch and a length only. It is weak at low pitches and
 * the ear hears a short tone as a quiet one, so each step up to 6 rings higher and longer than the
 * one before. Steps 7 and 8 start as quickly as step 6 and hold only its last note longer: a
 * higher pitch would be shrill.
 */
object Bell {
    /** One chime: its lowest note in Hz, the first two notes' length in ms, and the last one's. */
    private class Ring(val low: Int, val shortMs: Int, val longMs: Int)

    private val RINGS: List<Ring> = listOf(
        Ring(1_068, 80, 220),
        Ring(1_332, 90, 250),
        Ring(1_600, 90, 290),
        Ring(1_868, 100, 340),
        Ring(2_132, 120, 380),
        Ring(2_400, 130, 420),
        Ring(2_400, 130, 520),
        Ring(2_400, 130, 640),
    )

    private val PATTERNS: List<PlayBeepPattern> = RINGS.map { ring ->
        PlayBeepPattern(
            // 4 to 5 to 6: a pure major chord.
            listOf(
                PlayBeepPattern.Tone(ring.low, ring.shortMs),
                PlayBeepPattern.Tone(ring.low * 5 / 4, ring.shortMs),
                PlayBeepPattern.Tone(ring.low * 6 / 4, ring.longMs),
            ),
        )
    }

    /** The bell at [volume], a step of [BellVolume]; one out of its range is the nearest. */
    fun pattern(volume: Int): PlayBeepPattern =
        PATTERNS[volume.coerceIn(BellVolume.STEPS) - BellVolume.STEPS.first]

    /**
     * Sends the bell once with [dispatch], which says whether the Karoo is connected. A ring that
     * cannot go out is lost and logged, never tried again: a late bell warns nobody.
     */
    fun ring(volume: Int, dispatch: (KarooEffect) -> Boolean, log: RideLog) {
        try {
            if (!dispatch(pattern(volume))) log.w("bell.lost: no connection")
        } catch (e: RemoteException) {
            log.w("bell.lost: ${e.javaClass.simpleName}")
        }
    }
}

package com.alex.karoo.doppio.app.ride

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.RemoteException
import com.alex.karoo.doppio.app.DoppioApp
import com.alex.karoo.doppio.app.karoo.SdkKarooPort
import io.hammerhead.karooext.models.KarooEffect
import io.hammerhead.karooext.models.PlayBeepPattern

/**
 * A tap on a ride field whose On tap is Ring the bell (KE-167): the Karoo sends the field's
 * pending intent here. The bell goes out over the connection the extension service holds while
 * its fields are on a page.
 */
class BellReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val graph = (context.applicationContext as DoppioApp).graph
        val port = graph.port as? SdkKarooPort ?: return
        Bell.ring(port.service::dispatch, graph.log)
    }
}

/** The bell a tap rings on the Karoo's beeper. */
object Bell {
    /** Two strikes of one high tone, the second left to ring: "ding-ding". */
    val PATTERN = PlayBeepPattern(
        listOf(
            PlayBeepPattern.Tone(frequency = 2_800, durationMs = 120),
            PlayBeepPattern.Tone(frequency = null, durationMs = 60),
            PlayBeepPattern.Tone(frequency = 2_800, durationMs = 280),
        ),
    )

    /**
     * Sends the bell once with [dispatch], which says whether the Karoo is connected. A ring that
     * cannot go out is lost and logged, never tried again: a late bell warns nobody.
     */
    fun ring(dispatch: (KarooEffect) -> Boolean, log: RideLog) {
        try {
            if (!dispatch(PATTERN)) log.w("bell.lost: no connection")
        } catch (e: RemoteException) {
            log.w("bell.lost: ${e.javaClass.simpleName}")
        }
    }
}

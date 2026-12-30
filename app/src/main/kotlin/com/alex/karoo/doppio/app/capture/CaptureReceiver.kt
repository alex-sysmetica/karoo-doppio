package com.alex.karoo.doppio.app.capture

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.alex.karoo.doppio.app.CaptureTap
import com.alex.karoo.doppio.app.DoppioApp
import com.alex.karoo.doppio.app.core.model.VideoLength

/** A tap that captures the screen, while Doppio may capture at once ([CaptureState.direct]). */
class CaptureReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val request = CaptureIntents.requestOf(intent) ?: return
        (context.applicationContext as DoppioApp).graph.capture.tap(request)
    }
}

/** What the Karoo sends at a tap that captures the screen, and how it is read again. */
object CaptureIntents {
    private const val EXTRA_KIND = "doppio.capture"
    private const val EXTRA_SECONDS = "doppio.seconds"
    private const val EXTRA_BEEP = "doppio.beep"

    /**
     * The pending intent of [tap]: to [CaptureReceiver] or, where the rider has to be asked, to
     * [CaptureActivity]. In the foreground queue, so no other broadcast holds the capture up.
     */
    fun of(context: Context, tap: CaptureTap, flags: Int): PendingIntent {
        val to = if (tap.direct) CaptureReceiver::class.java else CaptureActivity::class.java
        val request = tap.request
        val intent = Intent(context, to)
            .putExtra(EXTRA_KIND, request.kind.name)
            .putExtra(EXTRA_SECONDS, request.seconds)
            .putExtra(EXTRA_BEEP, request.beep)
        return if (tap.direct) {
            intent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            PendingIntent.getBroadcast(context, request.requestCode, intent, flags)
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            PendingIntent.getActivity(context, request.requestCode, intent, flags)
        }
    }

    fun requestOf(intent: Intent?): CaptureRequest? {
        val kind = CaptureKind.entries.firstOrNull { it.name == intent?.getStringExtra(EXTRA_KIND) }
        val beep = intent?.getBooleanExtra(EXTRA_BEEP, true) ?: true
        return when (kind) {
            CaptureKind.SCREENSHOT -> CaptureRequest.screenshot(beep)
            CaptureKind.VIDEO -> {
                val seconds = intent?.getIntExtra(EXTRA_SECONDS, 0)
                    ?.takeIf { it in VideoLength.SECONDS } ?: VideoLength.DEFAULT
                CaptureRequest.video(seconds, beep)
            }
            null -> null
        }
    }
}

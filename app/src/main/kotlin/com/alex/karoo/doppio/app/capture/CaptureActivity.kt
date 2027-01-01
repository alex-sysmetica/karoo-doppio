package com.alex.karoo.doppio.app.capture

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import com.alex.karoo.doppio.app.DoppioApp

/**
 * A tap that captures the screen opens it while Doppio may not capture at once
 * ([CaptureState.direct], KE-216). It draws nothing. Without the rider's yes it opens Android's
 * dialog and hands the answer to [ProjectionGrabber]: that tap only asks, and the next one captures
 * ([ScreenCapture.allowed], KE-232). A no is kept: the fields and the app warn until the rider
 * allows it, and the next tap asks again. The app opens it from its warning, with no capture in
 * mind. With a yes from before it starts the capture that the tap asked for.
 *
 * Either starts while this page is still open, as Android lets only a visible app start the service
 * they need. A capture reads the screen once the page is gone.
 */
class CaptureActivity : Activity() {
    private val graph get() = (application as DoppioApp).graph

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when {
            // The dialog of the first copy is still open and answers this one.
            savedInstanceState != null -> Unit
            graph.grabber.allowed -> capture()
            else -> ask()
        }
    }

    private fun ask() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(manager.createScreenCaptureIntent(), ASK)
        } catch (e: ActivityNotFoundException) {
            graph.log.w("capture.ask ${e.message}")
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != ASK) return
        if (resultCode == RESULT_OK && data != null) {
            graph.runtime.setCaptureDeclined(false)
            graph.grabber.allow(data)
            graph.capture.allowed(CaptureIntents.requestOf(intent), SETTLE_MS)
            finish()
        } else {
            // Two quick taps open two dialogs: a no in one does not undo the yes in the other.
            graph.runtime.setCaptureDeclined(!graph.grabber.allowed)
            graph.log.i("capture.ask refused")
            finish()
        }
    }

    private fun capture() {
        CaptureIntents.requestOf(intent)?.let { graph.capture.tap(it, settleMs = SETTLE_MS) }
        finish()
    }

    private companion object {
        const val ASK = 1

        /** Until the ride page is alone on the screen again. */
        const val SETTLE_MS = 700L
    }
}

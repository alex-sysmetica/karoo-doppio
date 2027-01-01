package com.alex.karoo.doppio.app.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.alex.karoo.doppio.app.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Does nothing itself: Android gives the picture of the screen only to an app that has a foreground
 * service of this type, with its notification. It starts with the rider's yes, or the first
 * capture after it, and ends with the ride ([ServiceStay], KE-216). Main thread only.
 */
class CaptureService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        } else {
            0
        }
        val shown = try {
            ServiceCompat.startForeground(this, NOTIFICATION, notification(), type)
            true
        } catch (_: IllegalStateException) {
            false
        } catch (_: SecurityException) {
            false
        }
        // Nobody waits any more: the capture gave up on it.
        val awaited = waiting?.complete(shown) ?: false
        if (!shown || !awaited) stopSelf()
        return START_NOT_STICKY
    }

    private fun notification(): Notification {
        val name = getString(R.string.host_app_name)
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_LOW),
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tap_screenshot)
            .setContentTitle(name)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL = "capture"
        private const val NOTIFICATION = 216
        private const val START_MS = 3_000L

        /** Who waits for the service to be in the foreground. */
        private var waiting: CompletableDeferred<Boolean>? = null

        /**
         * Starts it and waits until it is in the foreground. False: Android refused, which it does
         * to an app it counts as in the background (since Android 12).
         */
        suspend fun start(context: Context): Boolean {
            val started = CompletableDeferred<Boolean>()
            waiting = started
            return try {
                context.startForegroundService(Intent(context, CaptureService::class.java))
                withTimeoutOrNull(START_MS) { started.await() } ?: false
            } catch (_: IllegalStateException) {
                false
            } catch (_: SecurityException) {
                false
            } finally {
                waiting = null
            }
        }

        /** Only after a [start] that was true: Android ends an app that stops it sooner. */
        fun stop(context: Context) {
            context.stopService(Intent(context, CaptureService::class.java))
        }
    }
}

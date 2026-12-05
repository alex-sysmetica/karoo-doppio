package com.alex.karoo.doppio.app.probe

import android.content.Intent
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import com.alex.karoo.doppio.app.BuildConfig
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.extension.KarooExtension
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The probe's extension service (ride build R0), under the probe ids: extension `doppioprobe`,
 * types `probe-1` … `probe-3` ([ProbeTile]).
 *
 * It logs its own life with times: create, unbind, rebind, destroy (the bind itself is the
 * library's `sdk` line), and every configuration change with `uiMode` and locale (S4, S6,
 * S10). While it runs it logs the 12 or 24 hour setting once a second (S15), runs the glyph
 * check in its own process (S1), and logs the Karoo's streams, the ride state and the active
 * page through [ProbeStreams] (S6, S8, S14).
 */
class ProbeExtension : KarooExtension(BuildConfig.EXTENSION_ID, BuildConfig.VERSION_NAME) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var karoo: KarooSystemService? = null
    private var streams: ProbeStreams? = null
    private val main = Handler(Looper.getMainLooper())

    override val types by lazy {
        (1..BuildConfig.FIELD_COUNT).map { ProbeTile(extension, it, scope) }
    }

    override fun onCreate() {
        super.onCreate()
        ProbeLog.init(this)
        ProbeLog.i(
            "svc",
            "create stamp=${BuildConfig.BUILD_STAMP} ext=$extension " +
                "types=${BuildConfig.FIELD_COUNT} " +
                "headerPx=${ProbeSwitches.HEADER_PX} frameMs=${ProbeSwitches.FRAME_MS} " +
                DeviceFacts.all(this),
        )
        DeviceFacts.logClockForms("svc")
        // The faces are read here, on the main thread; the check and its many lines run off it,
        // so they do not delay the bind and the first views.
        try {
            val faces = GlyphCheck.serviceFaces(this)
            scope.launch { GlyphCheck.run(faces, "svc") }
        } catch (e: Exception) {
            ProbeLog.e("glyph", "svc ${e.javaClass.simpleName}: ${e.message}")
        }
        val service = KarooSystemService(this)
        karoo = service
        service.connect { connected ->
            ProbeLog.i("svc", "karoo connected=$connected")
            // Subscribed after the library's registration loop, not inside it.
            if (connected) main.post { startStreams(service) }
        }
        scope.launch {
            while (isActive) {
                ProbeLog.i("clock", "tick ${DeviceFacts.clock(this@ProbeExtension)}")
                delay(CLOCK_MS)
            }
        }
    }

    private fun startStreams(service: KarooSystemService) {
        if (streams != null || karoo !== service) return
        streams = ProbeStreams(service).also { it.start() }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        ProbeLog.i("svc", "unbind")
        return super.onUnbind(intent)
    }

    override fun onRebind(intent: Intent?) {
        ProbeLog.i("svc", "rebind")
        super.onRebind(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        ProbeLog.i(
            "cfg",
            "svc ${DeviceFacts.uiMode(newConfig)} ${DeviceFacts.locale(newConfig)} " +
                DeviceFacts.clock(this),
        )
    }

    override fun onDestroy() {
        ProbeLog.i("svc", "destroy")
        main.removeCallbacksAndMessages(null)
        streams?.stop()
        streams = null
        karoo?.disconnect()
        karoo = null
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        /** How often the clock setting is logged. */
        const val CLOCK_MS = 1_000L
    }
}

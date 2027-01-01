package com.alex.karoo.doppio.app.capture

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Display
import android.view.Surface
import com.alex.karoo.doppio.app.ride.RideLog
import java.io.FileOutputStream
import java.time.LocalDateTime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Captures the screen with Android's media projection (KE-216).
 *
 * The rider allows it in Android's own dialog, which [CaptureActivity] opens. What the dialog
 * gives, [consent], is good until Doppio's process ends, up to Android 13; from 14 on for one
 * capture.
 *
 * The screen is read only while a capture runs: the projection starts with the first one and ends
 * with the last. [CaptureService] starts with the rider's yes and stays until the ride ends
 * ([ServiceStay]): Android lets nobody start it from a tap on the ride page, where Doppio itself is
 * in the background, so a capture may start at once only while it is up.
 *
 * Main thread only; the slow calls go to other threads by themselves.
 */
class ProjectionGrabber(private val context: Context, private val log: RideLog) : ScreenGrabber {
    private val files = CaptureFiles(context)
    private val main = Handler(Looper.getMainLooper())

    private var consent: Intent? = null

    /** [CaptureService] is in the foreground. */
    private var serviceUp = false

    private val stay = ServiceStay(MainScope(), ::endService)

    private val directNow = MutableStateFlow(false)
    override val direct: StateFlow<Boolean> = directNow.asStateFlow()

    /** Whether the rider has allowed it, so no dialog is due. */
    val allowed: Boolean get() = consent != null

    /** The rider said yes: [data] is what the dialog gave. */
    fun allow(data: Intent) {
        consent = data
        tellDirect()
    }

    private fun tellDirect() {
        directNow.value = allowed && serviceUp
    }

    /** Whether a ride is [on], as far as the Karoo's fields need the captures. */
    fun ride(on: Boolean) = stay.ride(on)

    private fun endService() {
        if (!serviceUp) return
        serviceUp = false
        CaptureService.stop(context)
        tellDirect()
    }

    /** A running projection and how many captures use it. [lost]: Android ended it. */
    private class Live(val projection: MediaProjection) {
        var users = 0
        val lost = CompletableDeferred<Unit>()
    }

    private val lock = Mutex()
    private var live: Live? = null

    override val asksEachTime: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    override suspend fun prepare() {
        stay.began()
        try {
            lock.withLock { startService() }
        } finally {
            stay.ended()
        }
    }

    override suspend fun picture(settleMs: Long): Grab = capture(settleMs) { live ->
        val screen = screen()
        val reader = ImageReader.newInstance(
            screen.widthPixels, screen.heightPixels, PixelFormat.RGBA_8888, 2,
        )
        val shown = try {
            val display = live.mirror("doppio-picture", screen, reader.surface)
            try {
                reader.shown()
            } finally {
                display.release()
            }
        } finally {
            reader.close()
        } ?: error("no picture of the screen")
        withContext(Dispatchers.IO) {
            write(CaptureKind.SCREENSHOT) { target ->
                FileOutputStream(target.file.fileDescriptor).let {
                    check(shown.compress(Bitmap.CompressFormat.PNG, 100, it)) { "not written" }
                    it.flush()
                }
            }
            shown.recycle()
        }
    }

    override suspend fun video(
        settleMs: Long,
        started: () -> Unit,
        untilStop: suspend () -> Unit,
    ): Grab = capture(settleMs) { live ->
        val screen = screen()
        withContext(Dispatchers.IO) {
            write(CaptureKind.VIDEO) { target ->
                val recorder = recorder()
                try {
                    recorder.prepareFor(target, screen)
                    val display = live.mirror("doppio-video", screen, recorder.surface)
                    try {
                        recorder.start()
                        withContext(Dispatchers.Main) {
                            started()
                            firstOf(untilStop) { live.lost.await() }
                        }
                        recorder.stop()
                    } finally {
                        display.release()
                    }
                } finally {
                    recorder.release()
                }
            }
        }
    }

    private suspend fun firstOf(a: suspend () -> Unit, b: suspend () -> Unit) = coroutineScope {
        select {
            async { a() }.onAwait {}
            async { b() }.onAwait {}
        }
        coroutineContext.cancelChildren()
    }

    /** Runs [grab] with a projection. A throw of it is a capture that failed. */
    private suspend fun capture(settleMs: Long, grab: suspend (Live) -> Unit): Grab {
        stay.began()
        return try {
            captureOnce(settleMs, grab)
        } finally {
            stay.ended()
        }
    }

    private suspend fun captureOnce(settleMs: Long, grab: suspend (Live) -> Unit): Grab {
        val live = lock.withLock {
            // One that Android has ended gives no picture any more, though its video is still saved.
            val running = live?.takeUnless { it.lost.isCompleted }
            (running ?: open())?.also { it.users++ }
        } ?: return Grab.NOT_ALLOWED
        return try {
            delay(settleMs)
            grab(live)
            Grab.SAVED
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            log.w("capture.failed ${e.javaClass.simpleName} ${e.message}")
            Grab.FAILED
        } finally {
            withContext(NonCancellable) { lock.withLock { leave(live) } }
        }
    }

    /** Whether [CaptureService] is up, started now if it was not. */
    private suspend fun startService(): Boolean {
        if (!serviceUp) {
            serviceUp = CaptureService.start(context)
            tellDirect()
        }
        if (!serviceUp) log.w("capture.refused: no service")
        return serviceUp
    }

    private suspend fun open(): Live? {
        val data = consent ?: return null
        if (!startService()) return null
        return try {
            val manager = context.getSystemService(MediaProjectionManager::class.java)
            val projection = checkNotNull(manager.getMediaProjection(Activity.RESULT_OK, data))
            Live(projection).also { made ->
                projection.registerCallback(
                    object : MediaProjection.Callback() {
                        override fun onStop() {
                            made.lost.complete(Unit)
                        }
                    },
                    main,
                )
                live = made
            }
        } catch (e: RuntimeException) {
            // The consent is used up: the next tap asks the rider again.
            log.w("capture.consent ${e.javaClass.simpleName} ${e.message}")
            forget()
            null
        }
    }

    private fun leave(left: Live) {
        if (--left.users > 0) return
        // All projections of one consent are one to Android: ending a lost one ends its successor.
        if (!left.lost.isCompleted) left.projection.stop()
        if (live !== left) return
        live = null
        if (asksEachTime) forget()
    }

    private fun forget() {
        consent = null
        endService()
        tellDirect()
    }

    private fun Live.mirror(name: String, screen: DisplayMetrics, to: Surface): VirtualDisplay =
        projection.createVirtualDisplay(
            name, screen.widthPixels, screen.heightPixels, screen.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, to, null, main,
        ) ?: error("no display $name")

    /** The whole screen, with even sides, as the video encoder asks. */
    private fun screen(): DisplayMetrics = DisplayMetrics().also {
        @Suppress("DEPRECATION")
        context.getSystemService(DisplayManager::class.java)
            .getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(it)
        it.widthPixels = it.widthPixels / 2 * 2
        it.heightPixels = it.heightPixels / 2 * 2
    }

    private fun recorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

    /** H.264 in an MP4, without sound. */
    private fun MediaRecorder.prepareFor(target: CaptureFiles.Target, screen: DisplayMetrics) {
        setVideoSource(MediaRecorder.VideoSource.SURFACE)
        setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        setOutputFile(target.file.fileDescriptor)
        setVideoEncoder(MediaRecorder.VideoEncoder.H264)
        setVideoSize(screen.widthPixels, screen.heightPixels)
        setVideoFrameRate(FRAMES)
        setVideoEncodingBitRate(BITS)
        prepare()
    }

    /** A file of [kind], kept when [fill] returns and dropped when it throws. */
    private inline fun write(kind: CaptureKind, fill: (CaptureFiles.Target) -> Unit) {
        val target = files.create(kind, LocalDateTime.now())
        var full = false
        try {
            fill(target)
            full = true
        } finally {
            if (full) target.keep() else target.drop()
        }
    }

    /**
     * The first picture of the screen. The display is empty until Android has put the screen on it,
     * and that emptiness may come first as a picture of one colour: one more follows it. When none
     * does within [PICTURE_MS], the screen itself is of one colour. `null`: nothing came at all.
     */
    private suspend fun ImageReader.shown(): Bitmap? {
        val came = Channel<Unit>(Channel.CONFLATED)
        setOnImageAvailableListener({ came.trySend(Unit) }, main)
        var last: Bitmap? = null
        withTimeoutOrNull(PICTURE_MS) {
            do {
                came.receive()
                val next = withContext(Dispatchers.Default) { acquireLatestImage()?.use(::copyOf) }
                if (next != null) last = next
            } while (last?.isOneColour() != false)
        }
        return last
    }

    private fun copyOf(image: Image): Bitmap {
        val plane = image.planes[0]
        // A row may be longer than the screen is wide.
        val wide = Bitmap.createBitmap(
            plane.rowStride / plane.pixelStride, image.height, Bitmap.Config.ARGB_8888,
        )
        wide.copyPixelsFromBuffer(plane.buffer)
        return Bitmap.createBitmap(wide, 0, 0, image.width, image.height)
    }

    private fun Bitmap.isOneColour(): Boolean {
        val pixels = IntArray(width * height)
        getPixels(pixels, 0, width, 0, 0, width, height)
        return pixels.all { it == pixels[0] }
    }

    private companion object {
        const val PICTURE_MS = 2_000L
        const val FRAMES = 30
        const val BITS = 4_000_000
    }
}

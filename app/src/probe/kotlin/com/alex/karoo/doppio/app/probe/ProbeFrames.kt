package com.alex.karoo.doppio.app.probe

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Debug
import android.os.Parcel
import android.os.SystemClock
import android.widget.RemoteViews
import com.alex.karoo.doppio.kit.CellViews
import io.hammerhead.karooext.internal.ViewEmitter
import io.hammerhead.karooext.models.ViewConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * The frames of one view, drawn on one reused bitmap of the view's size and sent through
 * `CellViews.of` with a header band of [ProbeSwitches.HEADER_PX].
 *
 * Still mode sends one frame, and one more when the theme or a switch changes. Frame mode sends
 * a new frame every [ProbeSwitches.FRAME_MS] (S5; S7 on a map page and while navigating). A
 * preview view keeps sending too, its frames marked PREVIEW, so a preview frame that lands in a
 * live tile shows (S6).
 *
 * Each frame shows the tile, the view session and the frame number, a ruler every 10 px down the
 * left edge, the header band and a line on the bottom row, so a screenshot tells which tile shows
 * which frame and where a row was cut. Each send is logged with its parcel size, the gap since
 * the last send and the heap; a send that throws is logged as failed.
 */
class ProbeFrames(
    private val context: Context,
    private val typeId: String,
    private val slot: Int,
    private val kind: ProbeTile.Kind,
    private val session: Int,
    private val config: ViewConfig,
    private val emitter: ViewEmitter,
) {
    @Volatile var sent = 0
        private set

    @Volatile var failed = 0
        private set

    private val clock = SimpleDateFormat("HH:mm:ss", Locale.ROOT)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private var lastSend = 0L

    suspend fun run() {
        val (w, h) = config.viewSize
        if (w <= 0 || h <= 0) {
            ProbeLog.w("frame", "skip type=$typeId s=$session size=${w}x$h")
            return
        }
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        var frame = 0
        var shown: String? = null
        while (currentCoroutineContext().isActive) {
            val framing = ProbeSwitches.frameMode(context)
            val filled = ProbeSwitches.filled(context)
            val night = night()
            val look = "framing=$framing filled=$filled night=$night"
            if (framing || look != shown) {
                frame++
                draw(canvas, bitmap, frame, framing, filled, night)
                send(bitmap, frame, framing, look)
                shown = look
            }
            delay(ProbeSwitches.FRAME_MS)
        }
    }

    private fun night(): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun draw(
        canvas: Canvas,
        bitmap: Bitmap,
        frame: Int,
        framing: Boolean,
        filled: Boolean,
        night: Boolean,
    ) {
        val w = bitmap.width
        val h = bitmap.height
        val fore = if (night) Color.WHITE else Color.BLACK
        bitmap.eraseColor(
            when {
                !filled -> Color.TRANSPARENT
                night -> Color.rgb(0x30, 0x30, 0x60)
                else -> Color.rgb(0xC8, 0xC8, 0xF0)
            },
        )
        val band = ProbeSwitches.HEADER_PX.coerceAtMost(h - 2)
        // The header band, as CellViews cuts it.
        ink.style = Paint.Style.FILL
        ink.color = if (night) Color.rgb(0x50, 0x50, 0x50) else Color.rgb(0xB0, 0xB0, 0xB0)
        canvas.drawRect(0f, 0f, w.toFloat(), band.toFloat(), ink)
        // The outline of the whole frame, and the bottom row in red.
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = 1f
        ink.color = fore
        canvas.drawRect(0.5f, 0.5f, w - 0.5f, h - 0.5f, ink)
        ink.color = Color.RED
        canvas.drawLine(0f, h - 1.5f, w.toFloat(), h - 1.5f, ink)
        // A ruler down the left edge: a tick every 10 px, a number every 50 px.
        ink.style = Paint.Style.FILL
        ink.color = fore
        ink.textSize = 12f
        for (y in 0 until h step 10) {
            val long = y % 50 == 0
            canvas.drawLine(0f, y + 0.5f, if (long) 18f else 8f, y + 0.5f, ink)
            if (long && y > 0) canvas.drawText("$y", 20f, y + 4f, ink)
        }
        ink.textSize = 16f
        canvas.drawText("P$slot header ${band}px", 48f, band - 8f, ink)
        val lines = listOf(
            "P$slot ${kind.name}${if (config.preview) " PREVIEW" else ""}",
            "s$session #$frame ${if (framing) "frame" else "still"} ${clock.format(Date())}",
            "view ${w}x$h grid ${config.gridSize.first}x${config.gridSize.second}",
        )
        ink.textSize = ((h - band) / 5f).coerceIn(12f, 28f)
        var y = band + ink.textSize + 4f
        for (line in lines) {
            if (y > h - 4f) break
            canvas.drawText(line, 48f, y, ink)
            y += ink.textSize + 4f
        }
    }

    private fun send(bitmap: Bitmap, frame: Int, framing: Boolean, look: String) {
        val views = CellViews.of(
            context.packageName, bitmap, ProbeSwitches.HEADER_PX, "probe $slot",
        )
        val parcel = parcelBytes(views)
        val now = SystemClock.elapsedRealtime()
        val gap = if (lastSend == 0L) -1 else now - lastSend
        try {
            emitter.updateView(views)
            sent++
            lastSend = now
            val rt = Runtime.getRuntime()
            ProbeLog.i(
                "frame",
                "sent type=$typeId s=$session n=$frame ${if (framing) "frame" else "still"} " +
                    "parcel=${parcel}B gapMs=$gap " +
                    "javaKb=${(rt.totalMemory() - rt.freeMemory()) / 1024} " +
                    "nativeKb=${Debug.getNativeHeapAllocatedSize() / 1024} $look",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed++
            ProbeLog.e(
                "frame",
                "failed type=$typeId s=$session n=$frame parcel=${parcel}B failed=$failed " +
                    "${e.javaClass.simpleName}: ${e.message}",
            )
        }
    }

    private fun parcelBytes(views: RemoteViews): Int {
        val parcel = Parcel.obtain()
        return try {
            views.writeToParcel(parcel, 0)
            parcel.dataSize()
        } finally {
            parcel.recycle()
        }
    }
}

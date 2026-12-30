package com.alex.karoo.doppio.app.ride

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import com.alex.karoo.doppio.app.CaptureTap
import com.alex.karoo.doppio.app.FieldTap
import com.alex.karoo.doppio.app.PageLink
import com.alex.karoo.doppio.app.RingBell
import com.alex.karoo.doppio.app.TapTarget
import com.alex.karoo.doppio.app.capture.CaptureIntents
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.TapLayer
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.model.FieldPlace
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.IconPaths
import com.alex.karoo.doppio.app.field.paint.FieldBitmaps
import com.alex.karoo.doppio.app.field.paint.FieldPainter
import com.alex.karoo.doppio.kit.CellViews
import io.hammerhead.karooext.internal.ViewEmitter
import io.hammerhead.karooext.models.UpdateGraphicConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * The ride side of one session: it paints each frame with its own painter, cuts it into the
 * header and the body ([CellViews]), with the tap's icon apart ([TapLayer]), stamps the session's
 * rhythm and sends it to the Karoo's view, all on its own lane. `updateView` blocks until the Karoo
 * returns, so a slow host stalls this field only, never the plan lane.
 *
 * The frame's size and bytes go to [log] once, at the first frame.
 */
class RideFieldHost(
    private val context: Context,
    private val emitter: ViewEmitter,
    fonts: FontBook,
    icons: IconPaths,
    private val log: RideLog,
    private val slot: FieldPlace,
) : FrameSink {
    private val lane = Dispatchers.IO.limitedParallelism(1)
    private val painter = FieldPainter(fonts, icons)

    /** Painted again by each frame of its size: the views copy it. Only the lane touches it. */
    private var bitmap: Bitmap? = null
    private var bytesWritten = false

    /** Whether the Karoo still draws its own header over the field. Only the lane touches it. */
    private var karooHeader = true

    /**
     * The tap's intent, asked for again only when the target changes: each ask is a call to the
     * system's process, and a frame goes out up to once a second. Only the lane touches it.
     */
    private val taps = LastMade(::intentOf)

    override suspend fun send(frame: FieldFrame, stamp: () -> Unit) = withContext(lane) {
        val tapLayer = TapLayer.of(frame.plan)
        val field = paint(tapLayer?.rest ?: frame.plan, frame.palette)
        if (!bytesWritten) {
            bytesWritten = true
            log.i(
                "frame.bytes ${slot.logged} view=${field.width}x${field.height} " +
                    "bytes=${field.allocationByteCount}",
            )
        }
        val click = frame.tap?.let(taps::of)
        val views = CellViews.of(
            context.packageName, field, frame.plan.headerBandPx, frame.description, click,
            column = tapLayer?.let {
                val icon = FieldBitmaps.render(it.column, frame.palette, painter, ground = false)
                CellViews.Column(icon, it.topPx)
            },
        )
        takeHeader()
        stamp()
        emitter.updateView(views)
    }

    /** While [frame] waits it leaves the lane free: a frame that comes meanwhile goes first. */
    override suspend fun standIn(stamp: () -> Unit, frame: suspend () -> FieldFrame?) =
        withContext(lane) {
            val made = frame() ?: return@withContext
            val views = CellViews.of(
                context.packageName, paint(made.plan, made.palette), made.plan.headerBandPx, made.description,
            )
            ensureActive()
            takeHeader()
            stamp()
            emitter.updateStandIn(views)
        }

    /**
     * Has the Karoo take its own header away: its icon and the name of the field. Not before the
     * field's first picture is ready to go, as the cell is empty without either, and the Karoo
     * can hold what it shows for more than half a second while a page opens (KE-198).
     *
     * Before the stamp, never between it and the picture: this call waits for the Karoo too, and
     * the SDK counts its gate from the picture. A stamp that is earlier by that wait would let
     * the next frame go too soon, and the SDK drops such a frame without a word.
     */
    private fun takeHeader() {
        if (!karooHeader) return
        try {
            val asked = SystemClock.elapsedRealtime()
            emitter.onNext(UpdateGraphicConfig(showHeader = false))
            karooHeader = false
            log.d { "view.header ${slot.logged} took=${SystemClock.elapsedRealtime() - asked}" }
        } catch (e: Exception) {
            log.w("view.config ${slot.logged} ${e.message}")
        }
    }

    private fun paint(plan: FieldPlan, palette: FieldPalette): Bitmap = if (REUSE_BITMAP) {
        FieldBitmaps.render(plan, palette, painter, into = bitmap, ground = true)
            .also { bitmap = it }
    } else {
        FieldBitmaps.render(plan, palette, painter, ground = true)
    }

    /** What the Karoo sends at a tap on the field. Immutable, as the Karoo's Android 12 asks. */
    private fun intentOf(tap: FieldTap): PendingIntent = when (tap) {
        is TapTarget -> pageOf(tap)
        is RingBell -> bell(tap)
        is CaptureTap -> CaptureIntents.of(context, tap, FLAGS)
    }

    /**
     * Opens [tap]'s page alone (KE-38): the app's own action, a new task, the field's number and
     * its size in its extras and the mark that a tap, not a card, sent it. One per target
     * ([TapTarget.requestCode]), as extras do not tell pending intents apart.
     */
    private fun pageOf(tap: TapTarget): PendingIntent {
        val intent = Intent(tap.link.action(context.packageName))
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(PageLink.EXTRA_SLOT, tap.number)
            .putExtra(PageLink.EXTRA_SPECIAL, tap.special)
            .putExtra(PageLink.EXTRA_CELL, tap.cell)
            .putExtra(PageLink.EXTRA_TAPPED, true)
        return PendingIntent.getActivity(context, tap.requestCode, intent, FLAGS)
    }

    /**
     * Rings the bell (KE-167): one intent per volume, to the app's own [BellReceiver]. The volume
     * is the request code too, as extras do not tell pending intents apart. In the foreground
     * queue, so the ring never waits behind the system's other broadcasts.
     */
    private fun bell(tap: RingBell): PendingIntent {
        val intent = Intent(context, BellReceiver::class.java)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            .putExtra(BellReceiver.EXTRA_VOLUME, tap.volume)
        return PendingIntent.getBroadcast(context, tap.volume, intent, FLAGS)
    }

    private companion object {
        /**
         * Paint each frame into the bitmap of the one before. The views copy it, so it is free
         * again once they are made. A torn frame on the device turns this off (S5).
         */
        const val REUSE_BITMAP = true

        const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }
}

package com.alex.karoo.doppio.app.ui.elements

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.alex.karoo.doppio.app.shell.CaptureCard
import com.alex.karoo.doppio.app.shell.CaptureCardGeometry
import com.alex.karoo.doppio.app.ui.CaptureThumbs
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.CardChrome
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.FocusLook
import com.alex.karoo.doppio.ui.android.elements.MarkSlot
import com.alex.karoo.doppio.ui.android.elements.Marks
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import com.alex.karoo.doppio.ui.kit.Dims
import kotlinx.coroutines.Job

/**
 * The view of [CaptureCard]: a card of a list on grey with the capture's picture, and when it was
 * made. While several are being marked it has a round mark in its corner, and the rider's colour
 * when it is marked. The picture is let go of while the card is off the page.
 */
class CaptureCardView(
    context: Context,
    private val thumbs: CaptureThumbs,
) : ElementView<CaptureCard>(context) {
    private val chrome = CardChrome()
    private val painter = CapturePainter()
    private val pen = TextPen()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private var card: CaptureCard? = null
    private var deps: UiDeps? = null
    private var picture: Bitmap? = null
    private var reading: Job? = null

    init {
        setWillNotDraw(false)
    }

    override val focus: FocusLook =
        FocusLook.Ring(CardChrome.LIST_RADIUS.toInt() + Dims.RING_GAP + Dims.RING)

    override fun bind(e: CaptureCard, deps: UiDeps) {
        speakOrHide(e.spoken)
        if (e.capture != card?.capture) letGo()
        card = e
        this.deps = deps
        if (isAttachedToWindow) read()
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        read()
    }

    override fun onDetachedFromWindow() {
        letGo()
        super.onDetachedFromWindow()
    }

    private fun read() {
        val card = card ?: return
        if (picture != null || reading?.isActive == true) return
        val w = (card.rect.w - 2 * CaptureCardGeometry.IN).toInt()
        picture = thumbs.now(card.capture, w)
        if (picture != null) return
        val h = CaptureCardGeometry.pictureHeight(card.rect.w).toInt()
        reading = thumbs.load(card.capture, w, h) {
            picture = it
            invalidate()
        }
    }

    private fun letGo() {
        reading?.cancel()
        reading = null
        picture = null
    }

    override fun onDraw(canvas: Canvas) {
        val card = card ?: return
        val deps = deps ?: return
        val w = width.toFloat()
        val inside = CaptureCardGeometry.IN.toFloat()
        val marked = card.picked == true
        chrome.drawCard(canvas, w, height.toFloat(), deps.palette, marked, CardChrome.LIST_RADIUS)

        val pictureH = CaptureCardGeometry.pictureHeight(width.toDouble()).toFloat()
        box.set(inside, inside, w - inside, inside + pictureH)
        painter.picture(canvas, deps, box, picture)
        card.length?.let { painter.film(canvas, deps, box, it) }
        card.picked?.let { drawMark(canvas, deps, it) }

        val label = card.label ?: return
        val h = CaptureCardGeometry.LABEL_H.toFloat()
        pen.set(deps.fonts, TextStyle.CAPTION, deps.palette.muted)
        pen.draw(canvas, label, inside, box.bottom, w - 2 * inside, h, TextAlign.CENTER)
    }

    /** A disc in the upper right corner of the picture: with a tick, [on], else an empty one. */
    private fun drawMark(canvas: Canvas, deps: UiDeps, on: Boolean) {
        val palette = deps.palette
        val x = box.right - MARK - MARK_IN
        val y = box.top + MARK + MARK_IN
        paint.style = Paint.Style.FILL
        paint.color = if (on) palette.accent else palette.page
        canvas.drawCircle(x, y, MARK, paint)
        if (on) {
            val ink = palette.onAccent
            Marks.draw(canvas, deps.icons, MarkIds.TICK, MarkSlot.CHEVRON, x, y, ink)
        } else {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = MARK_LINE
            paint.color = palette.muted
            canvas.drawCircle(x, y, MARK - MARK_LINE / 2, paint)
        }
    }

    private companion object {
        const val MARK = 23f
        const val MARK_IN = 9f
        const val MARK_LINE = 3f
    }
}

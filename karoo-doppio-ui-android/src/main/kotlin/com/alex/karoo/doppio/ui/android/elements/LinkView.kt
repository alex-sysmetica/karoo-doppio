package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.LinkButton
import com.alex.karoo.doppio.ui.LinkLook
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The view of [Link], by its look: [LinkLook.PLAIN], its word in the middle and no ground;
 * [LinkLook.BUTTON], a pill, white with an outline unless [Link.outline] is off, holding its mark
 * and its word as a row's icon and second line ([TextStyle.SUB], the row's grey), at the places of
 * [LinkButton]; with [Link.accent] it is filled in the rider's colour. The focus rings the pill and
 * changes no colour.
 */
class LinkView(context: Context) : ElementView<Link>(context) {
    private val pen = TextPen()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private var link: Link? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
    }

    /** Round ends, as a pill's. */
    override val focus: FocusLook
        get() = FocusLook.Ring(height / 2 + Dims.RING_GAP + Dims.RING)

    override fun bind(e: Link, deps: UiDeps) {
        speakOrHide(e.spoken)
        link = e
        this.deps = deps
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val e = link ?: return
        val deps = deps ?: return
        val palette = deps.palette
        val w = width.toFloat()
        val h = height.toFloat()
        when (e.look) {
            LinkLook.PLAIN -> {
                pen.set(deps.fonts, TextFamily.SANS, TEXT_WEIGHT, TEXT_SIZE, palette.link)
                pen.draw(canvas, e.text, 0f, (h - TEXT_SIZE) / 2, w, TEXT_SIZE, TextAlign.CENTER)
            }
            LinkLook.BUTTON -> {
                if (e.accent) {
                    box.set(0f, 0f, w, h)
                    paint.style = Paint.Style.FILL
                    paint.color = palette.accent
                    canvas.drawRoundRect(box, h / 2, h / 2, paint)
                } else if (e.outline) {
                    box.set(OUTLINE / 2, OUTLINE / 2, w - OUTLINE / 2, h - OUTLINE / 2)
                    paint.style = Paint.Style.FILL
                    paint.color = palette.page
                    canvas.drawRoundRect(box, h / 2, h / 2, paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = OUTLINE
                    paint.color = palette.line
                    canvas.drawRoundRect(box, h / 2, h / 2, paint)
                }
                val middle = ((height + 1) / 2).toFloat()
                e.mark?.let {
                    val cx = LinkButton.MARK_X.toFloat()
                    val ink = if (e.accent) palette.onAccent else palette.rowIcon
                    Marks.draw(canvas, deps.icons, it, MarkSlot.PILL, cx, middle, ink)
                }
                val ink = if (e.accent) palette.onAccent else palette.muted
                pen.set(deps.fonts, TextStyle.SUB, ink)
                val start = if (e.mark == null) LinkButton.PLAIN_PAD else LinkButton.TEXT_X
                val left = start.toFloat()
                pen.draw(canvas, e.text, left, (h - SUB_LINE) / 2, w - left, SUB_LINE)
            }
        }
    }

    private companion object {
        /** A dialog button's word on the Karoo: 12 sp, SemiBold. */
        const val TEXT_SIZE = 23f
        const val TEXT_WEIGHT = 600

        /** The outline of [LinkLook.BUTTON]. */
        const val OUTLINE = 2f

        /** A row's second line: its size is its line box. */
        val SUB_LINE = TextStyle.SUB.sizePx.toFloat()
    }
}

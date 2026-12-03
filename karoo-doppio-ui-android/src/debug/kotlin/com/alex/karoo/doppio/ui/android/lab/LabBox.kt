package com.alex.karoo.doppio.ui.android.lab

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import androidx.core.view.isEmpty
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.CardChrome
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.FocusLook
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * An element of the lab alone: a plain box with a [label] that takes any focus [look], so the
 * host's focus, taps and scroll show without the kit's element views.
 *
 * [parts]: how many stops sit on it side by side, each on a child view of its own. [tick]: it has
 * a tick on its top right corner, which carries a ring of its own while the box has the focus.
 * [faded]: as an unavailable option, which stays a stop.
 */
data class LabBox(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val label: String,
    val look: FocusLook,
    val parts: Int = 1,
    val tick: Boolean = false,
    val faded: Boolean = false,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/** The view of [LabBox]. */
@SuppressLint("ViewConstructor")
class LabBoxView(context: Context) : ElementView<LabBox>(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = TextPen()
    private val chrome = CardChrome()
    private val tickBox = RectF()
    private var box: LabBox? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
        clipChildren = false
    }

    override val focus: FocusLook get() = box?.look ?: super.focus

    override fun partView(part: Int): View = if (isEmpty()) this else getChildAt(part)

    override fun bind(e: LabBox, deps: UiDeps) {
        speakOrHide(e.spoken)
        box = e
        this.deps = deps
        pen.set(deps.fonts, TextStyle.SMALL, deps.palette.text)
        chrome.fade(this, available = !e.faded)
        if (childCount != (if (e.parts > 1) e.parts else 0)) {
            removeAllViews()
            if (e.parts > 1) repeat(e.parts) { addView(View(context)) }
        }
        val w = (e.rect.w.toInt() - 2 * INSET - (e.parts - 1) * GAP) / e.parts
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            child.setBackgroundColor(deps.palette.selectedFill)
            child.layoutParams = LayoutParams(w, e.rect.h.toInt() - 2 * INSET).apply {
                leftMargin = INSET + i * (w + GAP)
                topMargin = INSET
            }
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val box = box ?: return
        val deps = deps ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        when (val look = box.look) {
            // As a row: no ground of its own on the focus fill, which is under it.
            FocusLook.Fill -> if (!isActivated) {
                paint.color = deps.palette.sectionBand
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            is FocusLook.Ring -> {
                val r = (look.outerRadius - Dims.RING_GAP - Dims.RING).toFloat()
                paint.color = deps.palette.fill
                canvas.drawRoundRect(0f, 0f, w, h, r, r, paint)
            }
        }
        pen.draw(canvas, box.label, 0f, 0f, w, h, TextAlign.CENTER)
        if (box.tick) drawTick(canvas, deps, w, h)
    }

    /** The host's ring is under this view, so the tick's own ring and the gap go over it. */
    private fun drawTick(canvas: Canvas, deps: UiDeps, w: Float, h: Float) {
        chrome.tickBox(TickAt.CORNER, w, h, tickBox)
        val (x, y, r) = Triple(tickBox.centerX(), tickBox.centerY(), tickBox.width() / 2)
        if (isActivated) {
            paint.color = deps.palette.ring
            canvas.drawCircle(x, y, r + Dims.RING_GAP + Dims.RING, paint)
            paint.color = deps.palette.page
            canvas.drawCircle(x, y, r + Dims.RING_GAP, paint)
        }
        chrome.drawTick(canvas, tickBox, deps.palette, deps.icons, selected = true)
    }

    private companion object {
        const val INSET = 5
        const val GAP = 8
    }
}

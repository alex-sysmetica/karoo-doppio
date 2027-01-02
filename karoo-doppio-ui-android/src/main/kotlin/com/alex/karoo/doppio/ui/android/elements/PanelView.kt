package com.alex.karoo.doppio.ui.android.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.graphics.withClip
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.android.toPx
import com.alex.karoo.doppio.ui.kit.Dims
import kotlin.math.max

/**
 * The view of [Panel]: drafting paper with a fine and a coarse grid, and the inner element on it
 * with a soft shadow round it while [Panel.shadow] is on; with [Panel.border], a line round the
 * paper. Paper as wide as the screen has square corners. What a finger arranges is the inner
 * element's ([ArrangeView]). The factory makes it; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class PanelView(context: Context, factory: ElementViewFactory) :
    ElementView<Panel>(context), ArrangeView {
    private val inner = InnerElement(this, factory)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shape = Path()

    /** The inner element's box on the paper while it has a shadow, and the shadow round it. */
    private var card: Rect? = null
    private var shadow = CardShadow(CARD_RADIUS)
    private var corner = CARD_RADIUS
    private var deps: UiDeps? = null
    private var border = false
    private var radius = RADIUS
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    init {
        setWillNotDraw(false)
        clipChildren = false
    }

    override fun bind(e: Panel, deps: UiDeps) {
        speakOrHide(e.spoken)
        this.deps = deps
        border = e.border
        radius = if (e.rect.w < Dims.SCREEN_W) RADIUS else 0f
        val corner = inner.show(e.inner, e.rect, deps)?.cardRadius ?: CARD_RADIUS
        if (corner != this.corner) {
            this.corner = corner
            shadow = CardShadow(corner)
        }
        shadow.dress(deps.palette)
        card = e.inner?.takeIf { e.shadow }?.let {
            val on = e.rect.toPx()
            it.rect.toPx().apply { offset(-on.left, -on.top) }
        }
        invalidate()
    }

    override fun lift(x: Float, y: Float): Boolean {
        val view = inner.shown ?: return false
        return (view as? ArrangeView)?.lift(x - view.left, y - view.top) ?: false
    }

    override fun carry(dx: Float) {
        (inner.shown as? ArrangeView)?.carry(dx)
    }

    override fun put(keep: Boolean, then: (from: Int, to: Int) -> Unit) {
        (inner.shown as? ArrangeView)?.put(keep, then)
    }

    override fun onDraw(canvas: Canvas) {
        val palette = deps?.palette ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        shape.rewind()
        shape.addRoundRect(0f, 0f, w, h, radius, radius, Path.Direction.CW)
        paint.color = palette.panel
        canvas.drawPath(shape, paint)
        canvas.withClip(shape) {
            drawGrid(this, w, h, FINE_PITCH, FINE_LINE, palette.panelLineFine)
            drawGrid(this, w, h, COARSE_PITCH, COARSE_LINE, palette.panelLine)
            val card = card ?: return@withClip
            translate(card.left.toFloat(), card.top.toFloat())
            shadow.draw(this, card.width(), card.height(), 1f, 0f, 0f, 0f)
        }
        if (border) {
            edge.color = palette.panelBorder
            edge.strokeWidth = BORDER_W
            val half = BORDER_W / 2
            val r = max(0f, radius - half)
            canvas.drawRoundRect(half, half, w - half, h - half, r, r, edge)
        }
    }

    /** Lines both ways, the first of them one px outside the paper. */
    private fun drawGrid(canvas: Canvas, w: Float, h: Float, pitch: Float, line: Float, ink: Int) {
        paint.color = ink
        var at = GRID_START
        while (at < w || at < h) {
            canvas.drawRect(at, 0f, at + line, h, paint)
            canvas.drawRect(0f, at, w, at + line, paint)
            at += pitch
        }
    }

    private companion object {
        const val RADIUS = 16f

        /** A panel's border: 2 px inside its edge (KE-105). */
        const val BORDER_W = 2f

        const val GRID_START = -1f
        const val FINE_PITCH = 12f
        const val FINE_LINE = 1f
        const val COARSE_PITCH = 48f
        const val COARSE_LINE = 1f

        /** The corner the shadow goes round when the inner view reports none of its own. */
        const val CARD_RADIUS = 14f
    }
}

/**
 * The one inner element of a container view ([container]): its view, made by the [factory], as
 * the container's child. The container never knows the element's type.
 */
internal class InnerElement(
    private val container: ViewGroup,
    private val factory: ElementViewFactory,
) {
    private var type: Class<out Element>? = null
    private var view: ElementView<*>? = null

    /** The view of the element it shows; `null` while it shows none. */
    val shown: ElementView<*>? get() = view

    /**
     * Shows [e] at its place in the container, whose own place is [on], and returns its view;
     * `null` shows none. A view is kept while the type stays.
     */
    fun show(e: Element?, on: RectPx, deps: UiDeps): ElementView<*>? {
        if (e?.javaClass != type) {
            // Made first: an element that nobody registered a view for leaves the old one.
            val made = e?.let { factory.create(it, container.context) }
            container.removeAllViews()
            made?.let(container::addView)
            view = made
            type = e?.javaClass
        }
        if (e == null) return null
        return view?.also {
            it.layoutParams = placeIn(on, e.rect)
            it.bindAny(e, deps)
        }
    }
}

/**
 * The place of a child at [at] in a container at [on], both in the frame's coordinates. Rounded
 * as the host rounds, each edge by itself.
 */
internal fun placeIn(on: RectPx, at: RectPx): FrameLayout.LayoutParams {
    val outer = on.toPx()
    val child = at.toPx()
    return FrameLayout.LayoutParams(child.width(), child.height()).apply {
        leftMargin = child.left - outer.left
        topMargin = child.top - outer.top
    }
}

package com.alex.karoo.doppio.ui.android.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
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
 * paper. Paper as wide as the screen has square corners. The factory makes it; no
 * layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class PanelView(context: Context, factory: ElementViewFactory) : ElementView<Panel>(context) {
    private val inner = InnerElement(this, factory)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shape = Path()
    private val card = Path()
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
        card.rewind()
        e.inner?.takeIf { e.shadow }?.let {
            val box = RectF(it.rect.toPx())
            box.offset(-e.rect.toPx().left.toFloat(), -e.rect.toPx().top.toFloat())
            card.addRoundRect(box, corner, corner, Path.Direction.CW)
        }
        shadow.color = deps.palette.panel
        shadow.setShadowLayer(SHADOW_RADIUS, 0f, SHADOW_DOWN, deps.palette.cellShadow)
        invalidate()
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
            if (card.isEmpty) return@withClip
            // Round the inner element only, never under it: it may have no ground of its own.
            clipOutPath(card)
            drawPath(card, shadow)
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

        /** A blur of 6 px, 2 px down. */
        const val SHADOW_RADIUS = 4.33f
        const val SHADOW_DOWN = 2f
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

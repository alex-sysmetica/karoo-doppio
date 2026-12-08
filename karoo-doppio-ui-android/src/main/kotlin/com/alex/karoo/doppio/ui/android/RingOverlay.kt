package com.alex.karoo.doppio.ui.android

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.FocusLook
import com.alex.karoo.doppio.ui.kit.Dims
import kotlin.math.roundToInt

/**
 * Draws the focus of one layer: a ring round the focused view, or the fill of a row. The shape is
 * the view's own ([ElementView.focus]) round the part the stop sits on ([ElementView.partView]),
 * so no element type is named here.
 *
 * The focused view is drawn over its neighbours in its layer, with the ring or the fill right
 * under it. So what stands out of a view's bounds, such as a tick on a corner, is over the
 * ring, and a row's words are over the fill. The ring of a part inside the view is drawn over the
 * view: its own ground is under the parts.
 *
 * The focused part is `isActivated` while the ring shows. Two looks need it: a row draws no
 * ground of its own then and turns its grey words darker, and a card with a tick on its corner
 * rings the tick. Android hands `isActivated` on to the views inside the part.
 *
 * The ring keeps its full colour round a faded view, such as an unavailable option, so the focus
 * stays as clear as on any other stop. The fill of a row fades with its view.
 */
internal class RingOverlay(private val layer: ViewGroup) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = Dims.RING.toFloat()
    }
    private val path = Path()
    private val box = Rect()
    private val ring = RectF()

    /** The radii of the corners from the top left, x and y each. */
    private val radii = FloatArray(8)
    private var palette: UiPalette? = null

    /** The focused element's view; `null`: this layer shows no focus. */
    var view: ElementView<*>? = null
        private set

    /** The part of [view] the focus is on. */
    var part: View? = null
        private set

    /** Puts the focus on part [index] of [view]; `null`: on none. */
    fun aim(view: ElementView<*>?, index: Int, palette: UiPalette) {
        val part = view?.partView(index)
        if (part == null && this.part == null) return
        if (part !== this.part) {
            this.part?.isActivated = false
            part?.isActivated = true
        }
        this.view = view
        this.part = part
        this.palette = palette
        // On the same part too: a bind may have changed the look or the fade of the view, and
        // only the layer draws them.
        layer.invalidate()
    }

    /**
     * Draws the focus, in the layer's coordinates. The layer calls it right before [child] is
     * drawn and right after, [over] it.
     */
    fun draw(canvas: Canvas, child: View, over: Boolean) {
        val view = view ?: return
        val part = part ?: return
        if (child !== view || over != (part !== view)) return
        val palette = palette ?: return
        box.set(0, 0, part.width, part.height)
        layer.offsetDescendantRectToMyCoords(part, box)
        // A pill on its way in or to its new place takes its ring along (KE-102).
        box.offset(view.translationX.roundToInt(), view.translationY.roundToInt())
        when (val look = view.focus) {
            is FocusLook.Ring -> {
                colour(palette.ring, fade = 1f)
                drawRing(canvas, look)
            }
            FocusLook.Fill -> {
                colour(palette.focusFill, view.alpha)
                paint.style = Paint.Style.FILL
                canvas.drawRect(box, paint)
            }
        }
    }

    private fun colour(colour: Int, fade: Float) {
        paint.color = colour
        paint.alpha = (paint.alpha * fade).roundToInt()
    }

    private fun drawRing(canvas: Canvas, look: FocusLook.Ring) {
        // A stroke is drawn on its middle line.
        val half = Dims.RING / 2f
        ring.set(box)
        ring.inset(-Dims.RING_GAP - half, -Dims.RING_GAP - half)
        radii.fill(look.outerRadius - half)
        if (look.flatRight) radii.fill(0f, fromIndex = 2, toIndex = 6)
        path.rewind()
        path.addRoundRect(ring, radii, Path.Direction.CW)
        paint.style = Paint.Style.STROKE
        canvas.drawPath(path, paint)
    }
}

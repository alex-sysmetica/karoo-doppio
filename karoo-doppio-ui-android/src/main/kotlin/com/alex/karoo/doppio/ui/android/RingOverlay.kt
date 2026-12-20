package com.alex.karoo.doppio.ui.android

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.FocusLook
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.motion.RingFade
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
 * ground of its own then and turns its grey words stronger, and a card with a tick on its corner
 * rings the tick. Android hands `isActivated` on to the views inside the part.
 *
 * The ring keeps its full colour round a faded view, such as an unavailable option, so the focus
 * stays as clear as on any other stop. The fill of a row fades with its view.
 *
 * A ring that goes while its view stays on the layer, as round Next or Skip when ● opens the next
 * page, fades out where it was ([RingFade]), over the layer's views, unless the frame is still.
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

    /** A ring that went and is fading out: where it was, its colour, when it went. */
    private var fading: Fading? = null

    /** The focused element's view; `null`: this layer shows no focus. */
    var view: ElementView<*>? = null
        private set

    /** The part of [view] the focus is on. */
    var part: View? = null
        private set

    /**
     * Puts the focus on part [index] of [view]; `null`: on none. A ring that goes fades out unless
     * [still], where the rider sees it: [followed] is how far the layer just scrolled after what
     * its new content moved (`ShellFrame.anchored`).
     */
    fun aim(
        view: ElementView<*>?,
        index: Int,
        palette: UiPalette,
        still: Boolean = true,
        followed: Int = 0,
    ) {
        val part = view?.partView(index)
        if (part != null) fading = null
        if (part == null && this.part == null) return
        if (part !== this.part) {
            if (part == null && !still) fadeOut(followed)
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
                ringPath(look)
                paint.style = Paint.Style.STROKE
                canvas.drawPath(path, paint)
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

    /** [path] set to the ring of [look] round [box]. */
    private fun ringPath(look: FocusLook.Ring) {
        // A stroke is drawn on its middle line.
        val half = Dims.RING / 2f
        ring.set(box)
        ring.inset(-look.gap - half, -look.gap - half)
        radii.fill(look.outerRadius - half)
        if (look.flatRight) radii.fill(0f, fromIndex = 2, toIndex = 6)
        path.rewind()
        path.addRoundRect(ring, radii, Path.Direction.CW)
    }

    /**
     * Keeps the ring shown now as [fading], when its view stays on the layer: a pill that stays
     * from page to page. A view the new frame took away takes its ring with it at once.
     */
    private fun fadeOut(followed: Int) {
        val view = view ?: return
        val part = part ?: return
        val palette = palette ?: return
        val look = view.focus as? FocusLook.Ring ?: return
        if (view.parent !== layer || part.width == 0) return
        box.set(0, 0, part.width, part.height)
        layer.offsetDescendantRectToMyCoords(part, box)
        // The layout is still the one before, the scroll is not.
        box.offset(view.translationX.roundToInt(), view.translationY.roundToInt() + followed)
        ringPath(look)
        fading = Fading(Path(path), palette.ring, AnimationUtils.currentAnimationTimeMillis())
        layer.postInvalidateOnAnimation()
    }

    /** Draws the ring that is fading out, over the layer's views. The layer calls it last. */
    fun drawFading(canvas: Canvas) {
        val fading = fading ?: return
        val opacity = RingFade.opacity(AnimationUtils.currentAnimationTimeMillis() - fading.since)
        if (opacity <= 0.0) {
            this.fading = null
            return
        }
        colour(fading.colour, opacity.toFloat())
        paint.style = Paint.Style.STROKE
        canvas.drawPath(fading.path, paint)
        layer.postInvalidateOnAnimation()
    }

    private class Fading(val path: Path, val colour: Int, val since: Long)
}

package com.alex.karoo.doppio.app.debug.fieldapp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.View
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.field.IconOutline
import com.alex.karoo.doppio.app.field.MarkBox
import com.alex.karoo.doppio.app.field.ModifierPlace
import kotlin.math.roundToInt

/**
 * Drawings laid over each other on one box, each as its outline in its own tone
 * ([SheetColours.tone], by its order), for the field app's Icons page. Each outline runs inside
 * its ink, so its outer side is where that drawing ends, and equal edges cover each other.
 *
 * - [showFamily]: All on one box, the icons of a family whole, over the sheets' view box.
 * - [showCorner]: the modifiers of one corner close up: each one's mark alone, the lap badge as
 *   the circle of its ring, on a 38-unit view of the outer corner, with the corner's shared
 *   edges (39 across, −1 at the top or 39 at the bottom) in the aligned colour while
 *   [SheetLayer.MARK_EDGES] is on.
 *
 * Under them, the squares of the sheets as [layers] shows them. [hidden] leaves drawings out by
 * their order; a switch of [hidden], [layers] or [colours] only draws again. Main thread only, as
 * [art] and [outline].
 */
@SuppressLint("ViewConstructor")
class OverlayView(
    context: Context,
    private val art: SheetArt,
    private val outline: IconOutline,
) : View(context) {
    var layers: SheetLayers = SheetLayers.DEFAULT
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    var colours: SheetColours = SheetColours.LIGHT
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /** The drawings left out, by their order in [showFamily] or [showCorner]. */
    var hidden: Set<Int> = emptySet()
        set(value) {
            if (field == value) return
            field = value
            shown = BooleanArray(items.size) { it !in value }
            invalidate()
        }

    private var frame = UnitFrame(
        IconSheetView.VB_X,
        IconSheetView.VB_Y,
        IconSheetView.VB_W,
        IconSheetView.VB_H,
    )
    private var items: List<List<IconOutline.Area>> = emptyList()
    private var shown = BooleanArray(0)
    private var rim = FAMILY_W
    private var corner: Float? = null

    /** All on one box: [ids], a family's icons, each whole; an id without a drawing is empty. */
    fun showFamily(ids: List<IconId>) {
        show(SHEET, ids.map { listOfNotNull(outline.of(it)) }, FAMILY_W, null)
    }

    /**
     * The corner of [place] close up, with the mark of each modifier of that corner ([marks],
     * one per modifier, in the order of their tones).
     */
    fun showCorner(place: ModifierPlace, marks: List<MarkBox>) {
        val view = if (place == ModifierPlace.TOP) TOP_CORNER else BOTTOM_CORNER
        val edge = if (place == ModifierPlace.TOP) TOP_EDGE else BOTTOM_EDGE
        show(view, marks.map(outline::of), CORNER_W, edge)
    }

    private fun show(box: FloatArray, items: List<List<IconOutline.Area>>, w: Float, at: Float?) {
        val reshaped = frame.w / frame.h != box[2] / box[3]
        frame = UnitFrame(box[0], box[1], box[2], box[3])
        this.items = items
        shown = BooleanArray(items.size) { it !in hidden }
        rim = w
        corner = at
        if (reshaped) requestLayout()
        val inner = (width - paddingLeft - paddingRight).coerceAtLeast(0)
        frame.fit(paddingLeft.toFloat(), paddingTop.toFloat(), inner.toFloat())
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val given = MeasureSpec.getSize(widthMeasureSpec)
        val wide = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            (DEFAULT_DP * resources.displayMetrics.density).roundToInt()
        } else {
            given
        }
        val inner = (wide - paddingLeft - paddingRight).coerceAtLeast(0)
        val tall = frame.heightFor(inner.toFloat()).roundToInt() + paddingTop + paddingBottom
        setMeasuredDimension(wide, resolveSize(tall, heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val inner = (w - paddingLeft - paddingRight).coerceAtLeast(0)
        frame.fit(paddingLeft.toFloat(), paddingTop.toFloat(), inner.toFloat())
    }

    override fun onDraw(canvas: Canvas) {
        val c = colours
        val save = frame.enter(canvas)
        art.squares(canvas, layers, c)
        val at = corner
        if (at != null && SheetLayer.MARK_EDGES in layers) {
            art.line(canvas, EDGE_LEFT, at, EDGE_RIGHT, at, c.ok, EDGE_W, SheetArt.MARK_DASH)
            art.line(canvas, RIGHT, EDGE_TOP, RIGHT, EDGE_BOTTOM, c.ok, EDGE_W, SheetArt.MARK_DASH)
        }
        for (i in items.indices) {
            if (!shown[i]) continue
            val tone = c.tone(i)
            val areas = items[i]
            for (k in areas.indices) areas[k].outline(canvas, tone, rim, inside = true)
        }
        canvas.restoreToCount(save)
    }

    private companion object {
        /** The width the view takes where its parent sets none, in dp. */
        const val DEFAULT_DP = 340f

        /** View boxes in units: left, top, width, height. */
        val SHEET = floatArrayOf(
            IconSheetView.VB_X,
            IconSheetView.VB_Y,
            IconSheetView.VB_W,
            IconSheetView.VB_H,
        )
        val TOP_CORNER = floatArrayOf(8f, -9f, 38f, 38f)
        val BOTTOM_CORNER = floatArrayOf(8f, 11f, 38f, 38f)

        /** The outlines' width inside the ink, in units: a family's, a corner's marks'. */
        const val FAMILY_W = 0.32f
        const val CORNER_W = 0.4f

        /** The shared edges of the corners, in units: the right, the top and the bottom. */
        const val RIGHT = 39f
        const val TOP_EDGE = -1f
        const val BOTTOM_EDGE = 39f
        const val EDGE_LEFT = -5f
        const val EDGE_RIGHT = 44.5f
        const val EDGE_TOP = -10f
        const val EDGE_BOTTOM = 46f
        const val EDGE_W = 0.26f
    }
}

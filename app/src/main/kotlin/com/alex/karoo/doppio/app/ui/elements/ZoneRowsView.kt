package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import com.alex.karoo.doppio.app.core.field.BarShot
import com.alex.karoo.doppio.app.core.field.Shot
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import kotlin.math.ceil

/**
 * The view of [ZoneRows]: per row its label, then its zone chips, [ZoneRows.sizePx] high, each
 * drawn bare by the field module's own view, [ZoneRowSpec.perLine] to a line, or its bars under
 * each other (KE-206). Both are as wide as their plans; the rows stack as the screen sized them.
 * With a [ZoneRowSpec.loop] the first bar rides through the zones (KE-214).
 *
 * The registry makes the view with the field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class ZoneRowsView(context: Context, private val fieldDeps: FieldDeps) :
    ElementView<ZoneRows>(context) {
    private val label = TextPen()
    private val slots = ArrayList<PreviewSlot>()
    private val places = ArrayList<Place>()
    private val clock = LoopClock<BarShot>(this, fieldDeps.previews) { step() }
    private var rows: ZoneRows? = null

    /** The frame of the ride it was last asked to show. */
    private var frame: BarShot? = null
    private var bone = 0

    override val rides: Boolean get() = clock.now != null
    private var labelTops = FloatArray(0)

    init {
        setWillNotDraw(false)
        clipChildren = false
    }

    override fun bind(e: ZoneRows, deps: UiDeps) {
        speakOrHide(e.spoken)
        rows = e
        label.set(deps.fonts, ZoneRows.LABEL_STYLE, deps.palette.muted)
        val shots = e.rows.flatMap { row -> row.bars.ifEmpty { row.chips } }
        while (slots.size > shots.size) {
            val gone = slots.removeAt(slots.lastIndex)
            gone.cancel()
            removeView(gone.host)
        }
        while (slots.size < shots.size) {
            val i = slots.size
            slots += PreviewSlot(fieldDeps, context) { place(i) }.also { addView(it.host) }
        }
        val chipH = e.sizePx * FieldTokensGen.type.number.digitHeight
        labelTops = FloatArray(e.rows.size)
        places.clear()
        var top = 0.0
        e.rows.forEachIndexed { r, row ->
            labelTops[r] = top.toFloat()
            if (row.bars.isNotEmpty()) {
                val first = top + ZoneRows.BAR_DOWN
                row.bars.indices.mapTo(places) {
                    Place(0, (first + it * ZoneRows.BAR_STEP).toFloat())
                }
                top = first + row.bars.size * ZoneRows.BAR_STEP + GAP
                return@forEachIndexed
            }
            val perLine = row.perLine.coerceAtLeast(1)
            row.chips.forEachIndexed { k, _ ->
                val line = k / perLine
                places += Place(k % perLine, (top + CHIPS_DOWN + line * (chipH + GAP)).toFloat())
            }
            val lines = ceil(row.chips.size / perLine.toDouble())
            top += CHIPS_DOWN + lines * (chipH + GAP) + GAP
        }
        bone = deps.palette.fill
        clock.bind(e.rows.firstOrNull()?.loop)
        frame = clock.now
        shots.forEachIndexed { i, shot -> show(i, frame?.takeIf { i == 0 } ?: shot) }
        invalidate()
    }

    /** The next frame of the ride. One that was asked for already keeps its place. */
    private fun step() {
        val now = clock.now
        if (now == null || now == frame) return
        frame = now
        show(0, now)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        clock.seen(isVisible)
    }

    /** A chip or a bar has no card, so no skeleton: [bone] is only passed on. */
    private fun show(i: Int, shot: Shot) {
        slots[i].show(shot, CardLook.BARE, 1f, bone = bone)
    }

    /** A chip or a bar at its place, once its plan says how wide it is. */
    private fun place(i: Int) {
        val slot = slots.getOrNull(i) ?: return
        val place = places.getOrNull(i) ?: return
        val w = slot.shownW.toFloat()
        val params = childParams(w, slot.shownH.toFloat())
        // A frame of a ride is as large as the one before: no new layout for it.
        val now = slot.host.layoutParams
        if (now == null || now.width != params.width || now.height != params.height) {
            slot.host.layoutParams = params
        }
        slot.host.translationX = place.column * (w + GAP)
        slot.host.translationY = place.top
    }

    override fun onDraw(canvas: Canvas) {
        val rows = rows ?: return
        rows.rows.forEachIndexed { r, row ->
            val top = labelTops.getOrNull(r) ?: return
            label.draw(canvas, row.label, 0f, top, 0f, ZoneRows.LABEL_LINE.toFloat())
        }
    }

    /** Where a chip or a bar goes: its column in its line, and its line's top. */
    private data class Place(val column: Int, val top: Float)

    private companion object {
        /** Where a row's chips start, under its label. */
        val CHIPS_DOWN = ZoneRows.CHIPS_DOWN.toFloat()

        /** Between two chips, two lines of chips and two rows. */
        const val GAP = 8f
    }
}

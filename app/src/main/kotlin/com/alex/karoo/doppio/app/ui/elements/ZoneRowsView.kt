package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import com.alex.karoo.doppio.app.core.field.ChipShot
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide
import kotlin.math.ceil

/**
 * The view of [ZoneRows]: per row its label, then its zone chips, [ZoneRows.sizePx] high, each
 * drawn bare by the field module's own view, [ZoneRowSpec.perLine] to a line. The chips are as
 * wide as their plans; the rows stack as the screen sized them.
 *
 * The registry makes the view with the field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class ZoneRowsView(context: Context, private val fieldDeps: FieldDeps) :
    ElementView<ZoneRows>(context) {
    private val label = TextPen()
    private val slots = ArrayList<PreviewSlot>()
    private val places = ArrayList<Place>()
    private var rows: ZoneRows? = null
    private var labelTops = FloatArray(0)

    init {
        setWillNotDraw(false)
        clipChildren = false
    }

    override fun bind(e: ZoneRows, deps: UiDeps) {
        speakOrHide(e.spoken)
        rows = e
        label.set(deps.fonts, TextFamily.SANS, LABEL_WEIGHT, LABEL_SIZE, deps.palette.muted)
        val chips = e.rows.sumOf { it.chips.size }
        while (slots.size > chips) {
            val gone = slots.removeAt(slots.lastIndex)
            gone.cancel()
            removeView(gone.host)
        }
        while (slots.size < chips) {
            val i = slots.size
            slots += PreviewSlot(fieldDeps, context) { placeChip(i) }.also { addView(it.host) }
        }
        val chipH = e.sizePx * FieldTokensGen.type.number.digitHeight
        labelTops = FloatArray(e.rows.size)
        places.clear()
        var top = 0.0
        e.rows.forEachIndexed { r, row ->
            labelTops[r] = top.toFloat()
            val perLine = row.perLine.coerceAtLeast(1)
            row.chips.forEachIndexed { k, _ ->
                val line = k / perLine
                places += Place(k % perLine, (top + CHIPS_DOWN + line * (chipH + GAP)).toFloat())
            }
            val lines = ceil(row.chips.size / perLine.toDouble())
            top += CHIPS_DOWN + lines * (chipH + GAP) + GAP
        }
        var i = 0
        for (row in e.rows) for (chip in row.chips) show(i++, chip)
        invalidate()
    }

    private fun show(i: Int, chip: ChipShot) {
        slots[i].show(chip, CardLook.BARE, 1f)
    }

    /** A chip at its place, once its plan says how wide it is. */
    private fun placeChip(i: Int) {
        val slot = slots.getOrNull(i) ?: return
        val place = places.getOrNull(i) ?: return
        val w = slot.shownW.toFloat()
        slot.host.layoutParams = childParams(w, slot.shownH.toFloat())
        slot.host.translationX = place.column * (w + GAP)
        slot.host.translationY = place.top
    }

    override fun onDraw(canvas: Canvas) {
        val rows = rows ?: return
        rows.rows.forEachIndexed { r, row ->
            val top = labelTops.getOrNull(r) ?: return
            label.draw(canvas, row.label, 0f, top, 0f, LABEL_LINE)
        }
    }

    /** Where a chip goes: its column in its line, and its line's top. */
    private data class Place(val column: Int, val top: Float)

    private companion object {
        const val LABEL_SIZE = 15f
        const val LABEL_WEIGHT = 500
        const val LABEL_LINE = 18f

        /** The label's line and the 6 px under it: where a row's chips start. */
        const val CHIPS_DOWN = LABEL_LINE + 6f

        /** Between two chips, two lines of chips and two rows. */
        const val GAP = 8f
    }
}

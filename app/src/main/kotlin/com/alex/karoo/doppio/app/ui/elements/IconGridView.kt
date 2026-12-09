package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.field.paint.IconMark
import com.alex.karoo.doppio.app.shell.IconGrid
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide

/**
 * The view of [IconGrid]: bare value icons with their short names, five to a row on two rows, as
 * a panel's inner element. Each cell of the grid holds its icon, [IconGrid.boxPx] a side, with
 * its caption 4 px under it, both centred in the cell. The icons take the colour of their role in
 * the element's palette; the captions come finished, in the text colour (owner, 2026-12-09,
 * KE-105: grey read too faint).
 *
 * A drawing reaches past its box (an average bar above it): the view draws it whole. The panel's
 * view makes this view through the registry, with the field deps.
 */
@SuppressLint("ViewConstructor")
class IconGridView(context: Context, fieldDeps: FieldDeps) : ElementView<IconGrid>(context) {
    private val marks = IconMark(fieldDeps.paths)
    private val caption = TextPen()
    private val box = RectF()
    private var grid: IconGrid? = null
    private var inks = IntArray(0)

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: IconGrid, deps: UiDeps) {
        speakOrHide(e.spoken)
        grid = e
        val palette = FieldPalette.of(e.palette, ColourTableGen, FieldTokensGen)
        inks = IntArray(e.icons.size) { argbOf(palette, e.icons[it].role) }
        caption.set(deps.fonts, TextFamily.CONDENSED, WEIGHT, SIZE, deps.palette.text, TRACKING)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val grid = grid ?: return
        val cellW = (width - 2 * PAD_X) / COLUMNS
        val cellH = (height - 2 * PAD_Y) / ROWS
        val side = grid.boxPx.toFloat()
        val block = side + CAPTION_GAP + SIZE
        grid.icons.forEachIndexed { i, lead ->
            val left = PAD_X + (i % COLUMNS) * cellW
            val top = PAD_Y + (i / COLUMNS) * cellH + (cellH - block) / 2
            val iconLeft = left + (cellW - side) / 2
            box.set(iconLeft, top, iconLeft + side, top + side)
            marks.draw(canvas, lead.id, box, inks[i])
            val text = grid.captions.getOrNull(i) ?: return@forEachIndexed
            val captionTop = top + side + CAPTION_GAP
            caption.draw(canvas, text, left, captionTop, cellW, SIZE, TextAlign.CENTER)
        }
    }

    private companion object {
        const val COLUMNS = 5
        const val ROWS = 2

        /**
         * The grid's padding: 4 at the sides, so the icons spread towards the paper's edges and
         * each caption has 89.6 px (owner, 2026-12-09, KE-105), 10 at the top and the bottom.
         */
        const val PAD_X = 4f
        const val PAD_Y = 10f

        /**
         * The caption: condensed 700 at 15 px, as heavy as a picked option's word (owner,
         * 2026-12-09, KE-105), its line as high, 4 px under the icon.
         */
        const val SIZE = 15f
        const val WEIGHT = 700
        const val CAPTION_GAP = 4f

        /** In em. */
        const val TRACKING = 0.02f
    }
}

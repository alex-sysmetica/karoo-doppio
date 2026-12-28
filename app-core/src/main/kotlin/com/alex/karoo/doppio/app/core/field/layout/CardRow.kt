package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.PlacedCard
import com.alex.karoo.doppio.app.core.math.JsMath

/**
 * Cards side by side in one full-width field (KE-201): where each stands, how large its numbers
 * are, and the lines between them. What is in a card is a field of its own, so the engine plans
 * it as any other.
 *
 * To the Karoo the field is one card: it draws its fill behind the row and its border over it. So
 * the page can never show between two cards, and they share one line instead.
 */
internal object CardRow {
    /** A cell narrower than this has no room for a row: its first card stands alone. */
    private const val ROOM_FROM = 400

    /** How strong the cards are drawn that are not in focus. */
    private const val FAINT = 0.35

    /** One card's place in the row. */
    data class Place(val x: Int, val cell: CellMetrics)

    /**
     * The places of [count] cards in [cell], or `null` where the row has no room. Two neighbours
     * have the line between them in common, as the border of both: so the values of a card are as
     * far from it as those of a field are from its own border.
     */
    fun places(cell: CellMetrics, count: Int, le: LayoutEnv): List<Place>? {
        if (cell.w < ROOM_FROM || count < 2) return null
        val line = le.tokens.page.borderWidth
        val like = like(cell, le)
        val all = cell.w + (count - 1) * line
        val side = JsMath.round(all / count.toDouble())
        // The cards in the middle take what rounding leaves, so the row ends at the cell's edge.
        val middle = all - (count - 1) * side
        val widths = List(count) { i ->
            if (count > 2 && i == 1 || count == 2 && i == 0) middle else side
        }
        var x = 0
        return widths.map { w ->
            Place(x, like.copy(key = "${w}x${cell.h}", w = w)).also { x += w - line }
        }
    }

    /**
     * The numbers of a card in [cell]: those of the half-width cell of the same row, which the
     * card is a narrow one of. A row no half-width cell has takes the numbers of the highest one,
     * and its digits end where the full-width cell's do.
     */
    private fun like(cell: CellMetrics, le: LayoutEnv): CellMetrics {
        val row = le.cells.byKey(cell.key) ?: cell
        val halves = le.cells.all.filter { it.labelLines >= 2 }
        val twin = halves.firstOrNull { it.h == row.h }
        val digitsBottom = if (twin == null) {
            cell.digitsBottom
        } else {
            twin.digitsBottom + cell.digitsBottom - row.digitsBottom
        }
        return (twin ?: halves.maxBy { it.h }).copy(
            h = cell.h,
            digitsBottom = digitsBottom,
            derived = cell.derived,
        )
    }

    /**
     * The field of [w] × [h] with [cards]. [lines]: one between two cards, but none where the
     * rider has the Karoo's cards off and no field has a border. [focus]: the other cards are
     * faint.
     *
     * Its header band is the whole field. Where the Karoo makes the field lower between two
     * frames, the picture then gets lower as one and stays as wide, so every number stays in its
     * card. Cut at a band, the numbers would move to the right, away from their names.
     */
    fun plan(
        w: Int,
        h: Int,
        cards: List<PlacedCard>,
        lines: Boolean,
        focus: Int?,
        le: LayoutEnv,
    ): FieldPlan = FieldPlan(
        w = w,
        h = h,
        ops = if (lines) cards.drop(1).map { line(it.x, h, le) } else emptyList(),
        fit = cards.first().plan.fit,
        headerBandPx = h,
        cards = cards.mapIndexed { i, card ->
            card.copy(
                plan = card.plan.copy(headerBandPx = 0),
                alpha = if (focus != null && focus != i) FAINT else 1.0,
            )
        },
    )

    /** The line at the left edge [x] of a card, from the field's border to its border. */
    private fun line(x: Int, h: Int, le: LayoutEnv) = DrawOp.Box(
        l = x.toDouble(),
        t = 0.0,
        r = (x + le.tokens.page.borderWidth).toDouble(),
        b = h.toDouble(),
        radius = 0.0,
        role = ColourRole.CardEdge,
    )
}

package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.CellResolver
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.PlacedCard
import com.alex.karoo.doppio.app.core.math.JsMath

/**
 * The cards of one full-width field (KE-201): where each stands, how large its numbers are, and
 * the lines between them. What is in a card is a field of its own, so the engine plans it as any
 * other. They stand side by side, and one under the other in a field as high as that many rows of
 * a page, which the Karoo gives a field that is alone on its page or shares it with one more.
 *
 * To the Karoo the field is one card: it draws its fill behind the row and its border over it. So
 * the page can never show between two cards, and they share one line instead.
 */
internal object CardRow {
    /** A cell narrower than this has no room for a row: its first card stands alone. */
    private const val ROOM_FROM = 400

    /** How strong the cards are drawn that are not in focus. */
    private const val FAINT = 0.35

    /** Whether a row of cards has room in [cell]. */
    fun hasRoom(cell: CellMetrics): Boolean = cell.w >= ROOM_FROM

    /** One card's place in the field: its left edge [x] and its top [y]. */
    data class Place(val x: Int, val y: Int, val cell: CellMetrics)

    /**
     * The places of [count] cards in [cell], or `null` where the row has no room. Two neighbours
     * have the line between them in common, as the border of both: so the values of a card are as
     * far from it as those of a field are from its own border.
     */
    fun places(cell: CellMetrics, count: Int, le: LayoutEnv): List<Place>? {
        if (!hasRoom(cell) || count < 2) return null
        if (stacked(cell, count, le)) {
            val rows = parts(cell.h, count, le)
            val (_, like) = rows.first()
            return rows.map { (y, h) ->
                Place(x = 0, y, CellResolver.part(cell, h, like, le.cells))
            }
        }
        val like = like(cell, le)
        return parts(cell.w, count, le).map { (x, w) ->
            Place(x, y = 0, like.copy(key = "${w}x${cell.h}", w = w))
        }
    }

    /**
     * Whether [count] cards stand one under the other in [cell]: each is then at least as high as
     * the lowest full-width field of a page. Side by side they would have their names at the top
     * of a high field and their numbers at the bottom, with nothing between.
     */
    fun stacked(cell: CellMetrics, count: Int, le: LayoutEnv): Boolean {
        if (!hasRoom(cell) || count < 2) return false
        val lowest = le.cells.all.filter(::hasRoom).minOf { it.h }
        return parts(cell.h, count, le).minOf { (_, h) -> h } >= lowest
    }

    /** [length] px in [count] equal parts that share the lines between them: start and length. */
    private fun parts(length: Int, count: Int, le: LayoutEnv): List<Pair<Int, Int>> {
        val line = le.tokens.page.borderWidth
        val all = length + (count - 1) * line
        val side = JsMath.round(all / count.toDouble())
        // One in the middle takes what rounding leaves, so the last one ends at the field's edge.
        val middle = all - (count - 1) * side
        val odd = if (count > 2) 1 else 0
        var at = 0
        return List(count) { i ->
            val part = if (i == odd) middle else side
            (at to part).also { at += part - line }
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
        ops = if (lines) cards.drop(1).map { line(it, w, h, le) } else emptyList(),
        // Of the first card with values: an empty one fitted nothing.
        fit = (cards.firstOrNull { it.plan.fit != FitInfo.NONE } ?: cards.first()).plan.fit,
        headerBandPx = h,
        cards = cards.mapIndexed { i, card ->
            card.copy(
                plan = card.plan.copy(headerBandPx = 0),
                alpha = if (focus != null && focus != i) FAINT else 1.0,
            )
        },
    )

    /**
     * The line between [card] and the one before it, at its top or at its left edge, from the
     * field's border to its border.
     */
    private fun line(card: PlacedCard, w: Int, h: Int, le: LayoutEnv): DrawOp {
        val line = le.tokens.page.borderWidth
        val under = card.y > 0
        return DrawOp.Box(
            l = card.x.toDouble(),
            t = card.y.toDouble(),
            r = (if (under) w else card.x + line).toDouble(),
            b = (if (under) card.y + line else h).toDouble(),
            radius = 0.0,
            role = ColourRole.CardEdge,
        )
    }
}

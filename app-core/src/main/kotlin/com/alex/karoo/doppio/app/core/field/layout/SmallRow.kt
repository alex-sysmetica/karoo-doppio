package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.PlacedCard
import com.alex.karoo.doppio.app.core.math.JsMath

/**
 * A row of cards in small (KE-221), as wide as a field that has no room for it. The app's lists
 * show a Trio like this, alone: the picture is as high as the row, so it is lower than its cell.
 * The Karoo's own list, whose picture has a size of its own, shows it on a [PagePiece].
 */
internal class SmallRow private constructor(
    /** Its cards, their tops at the [plan]'s. */
    val cards: List<PlacedCard>,
    /** How high it is. */
    val high: Int,
    /** Its size in shares of the whole row's. */
    val scale: Double,
) {
    /** The lines between the cards, from [top] down: as thin as those of the row itself. */
    fun lines(top: Int, le: LayoutEnv): List<DrawOp> {
        val line = le.tokens.page.borderWidth.toDouble()
        return cards.drop(1).map {
            DrawOp.Box(
                l = it.x.toDouble(), t = top.toDouble(), r = it.x + line,
                b = (top + high).toDouble(), radius = 0.0, role = ColourRole.CardEdge,
            )
        }
    }

    companion object {
        /** [row], a plan of a cell of the page's full width, [w] px wide. */
        fun of(row: FieldPlan, w: Int): SmallRow {
            val scale = w / row.w.toDouble()
            val cards = row.cards.map { card ->
                PlacedCard(JsMath.round(card.x * scale), card.plan, card.alpha, scale = scale)
            }
            return SmallRow(cards, JsMath.round(row.h * scale), scale)
        }

        /** The picture of [row] alone, [w] px wide. */
        fun plan(row: FieldPlan, w: Int, le: LayoutEnv): FieldPlan = of(row, w).run {
            FieldPlan(w, high, lines(top = 0, le), row.fit, headerBandPx = 0, cards)
        }
    }
}

package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldPlan
import kotlin.math.max
import kotlin.math.sqrt

/**
 * A row of cards in small as a piece of a page (KE-221): the whole row from side to side, and over
 * and under it the ends of two ordinary fields each. The Karoo's list of fields shows a Trio like
 * this: its picture is as high as any other's, and so it is seen to be a full-width field.
 *
 * The host draws the card behind the picture and its border round it, as for every field. The page
 * and the fields on it stay inside that border, and inside its round corners. What is behind the
 * row is the card itself.
 */
internal object PagePiece {
    /** Between the row and the fields over and under it, and half of what is between two fields. */
    private const val ROW_GAP = 6.0
    private const val HALF_GAP = 1.0

    /** From one point of a round corner to the next, in px of height. */
    private const val STEP = 0.5

    /** [row], a plan of a cell of the page's full width, in a field of [cell]'s size. */
    fun plan(cell: CellMetrics, row: FieldPlan, le: LayoutEnv): FieldPlan {
        val small = SmallRow.of(row, cell.w)
        val top = (cell.h - small.high) / 2
        val line = le.tokens.page.borderWidth.toDouble()
        val round = le.tokens.page.cornerRadius.toDouble()
        val inner = round * small.scale
        val side = Side(cell.w.toDouble(), top.toDouble(), line, round - line, inner)
        val foot = (cell.h - top - small.high).toDouble()
        val under = Side(cell.w.toDouble(), foot, line, round - line, inner)
        val h = cell.h.toDouble()
        return FieldPlan(
            w = cell.w,
            h = cell.h,
            ops = side.ops { it } + under.ops { h - it } + small.lines(top, le),
            fit = row.fit,
            headerBandPx = 0,
            cards = small.cards.map { it.copy(y = top) },
        )
    }

    /**
     * What is over the row, [edge] px high, in a picture [w] px wide with a border of [line] px.
     * [outer]: the radius of the picture's own corners inside the border; [inner]: that of the
     * row's and of the fields' corners.
     */
    private class Side(
        private val w: Double,
        private val edge: Double,
        private val line: Double,
        private val outer: Double,
        private val inner: Double,
    ) {
        /** Where the fields over the row end. */
        private val foot = edge - ROW_GAP

        /** The page, the two fields on it, and the row's edge. [at]: a height, or its mirror. */
        fun ops(at: (Double) -> Double): List<DrawOp> {
            val left = field { it }
            val right = field { w - it }
            return listOf(
                poly(page(), ColourRole.PiecePage, at),
                poly(left.shape, ColourRole.PieceField, at),
                poly(right.shape, ColourRole.PieceField, at),
                stroke(left.edge, at),
                stroke(right.edge, at),
                stroke(rowEdge(line / 2), at),
            )
        }

        private fun poly(
            points: List<Pair<Double, Double>>,
            role: ColourRole,
            at: (Double) -> Double,
        ) = DrawOp.Poly(points.flatMap { (x, y) -> listOf(x, at(y)) }, role)

        private fun stroke(points: List<Pair<Double, Double>>, at: (Double) -> Double) =
            DrawOp.Stroke(
                points.flatMap { (x, y) -> listOf(x, at(y)) }, line, ColourRole.CardEdge,
                round = false,
            )

        /** The page down to the row, whose round corners leave a bit of it at both sides. */
        private fun page(): List<Pair<Double, Double>> {
            val sides = heights(line, edge + inner).map { line + cut(outer, it - line) to it }
            val row = rowEdge(0.0).map { (x, y) -> x.coerceIn(line, w - line) to y }
            return sides.asReversed() + sides.map { (x, y) -> w - x to y } + row.asReversed()
        }

        /** The row's upper edge from its left side to its right one, [half] a line inside it. */
        private fun rowEdge(half: Double): List<Pair<Double, Double>> {
            val corner = heights(edge, edge + inner)
                .map { half + cut(inner, it - edge) to it + half }.asReversed()
            return corner + corner.asReversed().map { (x, y) -> w - x to y }
        }

        /** The field over the left half of the row; [x] mirrors it to the right one. */
        private fun field(x: (Double) -> Double): Field {
            val end = w / 2 - HALF_GAP
            val rows = heights(line, foot)
            fun own(y: Double) = cut(inner, foot - y)
            val left = rows.map { line + max(cut(outer, it - line), own(it)) to it }
            val right = rows.map { end - own(it) to it }
            // Its edge starts where its own corner is, not the picture's.
            val half = line / 2
            val edge = left.filter { (_, y) -> own(y) >= cut(outer, y - line) }
                .map { (x, y) -> x + half to y - half } +
                right.asReversed().map { (x, y) -> x - half to max(line, y - half) }
            fun List<Pair<Double, Double>>.placed() = map { (at, y) -> x(at) to y }
            return Field((left + right.asReversed()).placed(), edge.placed())
        }

        /** The heights a round corner is drawn by, both ends among them. */
        private fun heights(from: Double, to: Double): List<Double> =
            generateSequence(from) { it + STEP }.takeWhile { it < to }.toList() + to

        /** How much a corner of [radius] takes off a side, [off] px from where it starts. */
        private fun cut(radius: Double, off: Double): Double {
            val d = (radius - off).coerceIn(0.0, radius)
            return radius - sqrt(radius * radius - d * d)
        }
    }

    /** A field's outline, and the part of it that is its own border. */
    private class Field(
        val shape: List<Pair<Double, Double>>,
        val edge: List<Pair<Double, Double>>,
    )
}

package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.BoldStroke
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.CellResolver
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.PlacedCard
import com.alex.karoo.doppio.app.core.field.isMain
import com.alex.karoo.doppio.app.core.math.JsMath
import kotlin.math.max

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
     * the lowest full-width field of a page. Side by side their numbers, no larger than a card is
     * wide, would leave most of so high a field empty.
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
     * How the numbers of a high row stand: [up] px over the line of the other fields, each as large
     * as its card is wide, up to [most] px.
     */
    class Raise(val up: Int, val most: Int)

    /**
     * The numbers of a row of cards in [cell] in the middle between the header and the field's
     * lower edge, as large as the cards are wide, where the row has the height; `null` where the
     * header is as close as that edge, as in the low rows. [sample]: a card of the row with a
     * number of three digits, and with a second value where one of the cards has one ([pair]), as
     * the engine plans it in [style]. It is a sample, not what the cards show, so no number moves
     * as another one ticks, and all of a row stand on one line. [slash]: a card of the row has a
     * second value with a "/", which reaches under its line.
     */
    fun raise(
        cell: Cell,
        sample: FitInfo,
        pair: Boolean,
        slash: Boolean,
        style: FieldStyle,
        le: LayoutEnv,
    ): Raise? {
        val digit = le.tokens.type.number.digitHeight
        val name = (sample.labelTop ?: cell.m.capsTop1.toDouble()) + cell.m.caps
        val reach = if (slash) foot(sample.second, le) else 0.0
        val header = max(name, sample.secondBaseline?.plus(reach) ?: 0.0)
        val over = cell.baseline - sample.main * digit - header
        if (over <= cell.m.h - cell.baseline) return null
        val most = max(sample.main, JsMath.floor((cell.m.h - header - 2 * AIR) / digit))
        val size = max(sample.main, widest(THREE, pair, cell, most, style, le))
        val line = JsMath.round((header + cell.m.h + size * digit) / 2)
        return Raise(max(0, cell.baseline - line), most)
    }

    /**
     * The largest size up to [most] px at which [text] fits the width of [cell], with the card's
     * own inset on its left too: its first digit starts no further left than the icons and the bar
     * over it, whichever digit it is.
     */
    private fun widest(
        text: String,
        pair: Boolean,
        cell: Cell,
        most: Int,
        style: FieldStyle,
        le: LayoutEnv,
    ): Int {
        val high = Cells.of(cell.m.copy(valueSize = most), cell.exact, le)
        val alone = ValueRun.aloneSize(high, text, le) { BoldStroke.stroke(style.mainBold, it) / 2 }
        fun left(size: Int): Double {
            val end = Cells.of(cell.m.copy(valueSize = size), cell.exact, le).valueRight
            val bold = RunBold.main(style, size)
            return end - ValueRun.em(text, le) * size +
                ValueRun.inkStart(text, size, compact = false, le, bold)
        }
        var inside = alone
        while (inside > 1 && left(inside) < cell.m.rightInset) inside--
        // A larger second value takes its share of the main, as in Header.
        val share = if (pair) style.secondaryRules.mainShare(style.secondarySize) else 1.0
        return JsMath.floor(inside * share)
    }

    /**
     * [plan] of the card of [values] in [cell] as [raise] has the numbers of its row. A number is
     * measured as the digits its value usually has ([FieldContent.Values.mainRoom]), three at
     * least: so beats and watts keep their size from 0 to 999 and a speed from 0.0 to 99.9. Only a
     * longer text is smaller. A card without a second value has a larger number, where a large
     * second value takes its share of the main. Words keep theirs.
     *
     * [fitted]: the size the card's own plan has for a text in the place of its number. None gets
     * smaller than that.
     */
    fun raised(
        plan: FieldPlan,
        values: FieldContent.Values,
        cell: Cell,
        style: FieldStyle,
        raise: Raise,
        le: LayoutEnv,
        fitted: (text: String) -> Int,
    ): FieldPlan {
        val up = lifted(plan, raise.up)
        val text = when (val main = values.main) {
            is MainText.Text -> main.text
            MainText.Dashes -> DASHES
            is MainText.Words -> return up
        }
        val usual = listOf(THREE, values.mainRoom ?: THREE).maxBy { ValueRun.em(it, le) }
        val long = ValueRun.em(text, le) >= ValueRun.em(usual, le)
        val wide = if (long) text else usual
        val least = if (long) plan.fit.main else fitted(usual)
        val pair = values.second != null
        val size = max(least, widest(wide, pair, cell, raise.most, style, le))
        if (size == plan.fit.main) return up
        // A larger number ends its ink at the same place: its box reaches a little further.
        val end = if (size <= cell.m.valueSize) {
            cell.valueRight
        } else {
            Cells.of(cell.m.copy(valueSize = size), cell.exact, le).valueRight
        }
        val number = ValueRun.place(
            text, size, Anchor.RIGHT, end, (cell.baseline - raise.up).toDouble(),
            BarPlace.mainRole(values, style), le, RunBold.main(style, size),
        )
        val rest = up.ops.filterNot { it.isOfMain }
        return up.copy(ops = rest + number, fit = plan.fit.copy(main = size))
    }

    private const val DASHES = "--"
    private const val THREE = "000"

    /** The clear px over and under the numbers of a high row, at least. */
    private const val AIR = 12.0

    private val DrawOp.isOfMain: Boolean
        get() = this is DrawOp.Glyph && role.isMain || this is DrawOp.Box && role.isMain ||
            this is DrawOp.Poly && role.isMain

    /** How far a "/" of [size] px reaches under its line. */
    private fun foot(size: Int, le: LayoutEnv): Double =
        le.metrics.text(Face.VALUE, size.toDouble(), "/").descent

    /** [plan] of a card with its main value, a number or words, [by] px higher. */
    private fun lifted(plan: FieldPlan, by: Int): FieldPlan {
        if (by == 0) return plan
        // The name's lines come first; words in the main's place are a line of the same face.
        var nameLines = if (plan.fit.name.isEmpty()) 0 else plan.fit.name.count { it == '\n' } + 1
        val ops = plan.ops.map { op ->
            if (op is DrawOp.Line && op.face == Face.LABEL) {
                if (nameLines-- > 0) op else op.copy(baseline = op.baseline - by)
            } else if (op is DrawOp.Glyph && op.role.isMain) {
                op.copy(baseline = op.baseline - by)
            } else if (op is DrawOp.Box && op.role.isMain) {
                op.copy(t = op.t - by, b = op.b - by)
            } else if (op is DrawOp.Poly && op.role.isMain) {
                op.copy(pts = op.pts.mapIndexed { i, at -> if (i % 2 == 1) at - by else at })
            } else {
                op
            }
        }
        return plan.copy(ops = ops)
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

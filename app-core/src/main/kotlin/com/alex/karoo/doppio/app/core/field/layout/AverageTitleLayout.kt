package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.math.JsMath
import com.alex.karoo.doppio.app.core.model.gen.HeaderIconIds
import kotlin.math.max
import kotlin.math.min

/**
 * A card of a row with its average in the place of its name ([AverageTitle]): the main value's icon
 * and the average on one of Header's two lines, the bar of the rider's zones over the card's whole
 * width on the other, and the main value under them.
 *
 * It is Header's own plan of the value and its average, whose parts change places: so every line,
 * the average's size and the main value are as in the card beside it. The average has both icons
 * before it, the main one and its own. Its number and its icon have the colour of any second value,
 * or that of the name it stands for ([FieldStyle.averageAsName], [ColourRole.NameIcon]).
 */
internal object AverageTitleLayout {
    /** The clear px over an average on the first line. */
    private const val TOP_CLEAR = 6

    /** The clear px between the average and a bar under it. */
    private const val CLEAR = 3

    /** The clear px between the icons and an average of three digits, and the least of them. */
    private const val AFTER_ICONS = 8
    private const val LEAST_AFTER = 4

    /** The least from one icon to the next, in boxes of an icon: their drawings stay apart. */
    private const val LEAST_STEP = 0.95

    /** The room an average has before the icons, so that nothing moves as its digits change. */
    private const val THREE = "000"

    /** A lower bar has no room for the number of a zone ([BarGeometry]). */
    private const val LEAST_H = 14

    /** Whether [spec] is such a card. */
    fun has(spec: FieldSpec): Boolean =
        spec.style.averageTitle != AverageTitle.OFF &&
            spec.content is FieldContent.Values && spec.content.bar != null &&
            spec.content.second != null

    fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan {
        val values = spec.content as FieldContent.Values
        // With the average under the name in any case: where the bar stands is the setting's.
        val style = spec.style.copy(
            averageTitle = AverageTitle.OFF, line = Line.BELOW, averageBar = false,
        )
        val bar = checkNotNull(values.bar)
        val plain = spec.copy(content = values.copy(bar = null), style = style)
        val pair = HeaderLayout.plan(plain, le)
        val low = pair.fit.secondBaseline
        // No room for an average: the card keeps its name.
        if (low == null || pair.fit.second == 0) {
            return HeaderLayout.plan(spec.copy(style = style), le)
        }

        val m = spec.cell.m
        val digits = JsMath.round(pair.fit.second * digitHeight(pair, le))
        // The first of Header's two lines, where the next card has its name.
        val first = m.capsTop2?.first() ?: m.capsTop1
        val nameLine = first + m.caps
        val below = spec.style.averageTitle == AverageTitle.BAR_BELOW
        // The average on the name's line; a large one comes down as far as the card's top asks.
        val average = if (below) max(nameLine, TOP_CLEAR + digits) else JsMath.round(low)
        val foot = if (below) JsMath.round(low) else nameLine
        val top = if (below) {
            min(max(foot - digits, average + CLEAR), foot - LEAST_H)
        } else {
            min(max(first, foot - digits), foot - LEAST_H)
        }
        val box = BarBox(
            l = m.rightInset.toDouble(), t = top.toDouble(),
            r = spec.cell.inkRight.toDouble(), b = foot.toDouble(),
            asHeartRate = style.zonesAlike,
        )

        val icons = pair.ops.filterIsInstance<DrawOp.Icon>()
        val own = icons.take(values.icons.size)
        val second = icons.drop(values.icons.size).firstOrNull()
        val role = if (spec.style.averageAsName) ColourRole.Name else ColourRole.Secondary
        // The pair has no bar, so it does not know the zone of its number.
        val main = BarPlace.mainRole(values, style)
        val up = low - average
        val shown = own.map { if (below || second == null) it else level(it, second, spec, le) }
        val clear = shown.firstOrNull()?.let { box.clearOf(it, le) } ?: box
        val size = sizeBeside(shown, second, pair, spec, le)
        val its = second?.let { beside(shown, it, size, pair, spec, le) }
        val rest = pair.ops
            .mapNotNull { op -> moved(op, role, up)?.let { BarPlace.withMain(it, main) } }
        val numbers = if (size == pair.fit.second) {
            rest
        } else {
            rest.filterNot { it.isOfTheAverage(role) } +
                smaller(size, average.toDouble(), pair, spec, role, le)
        }
        val ops = shown + listOfNotNull(its) + numbers + BarDrawing.ops(clear, bar, style, le)
        return pair.copy(
            ops = ops,
            // It has no name to draw.
            fit = pair.fit.copy(
                second = size, name = "", secondBaseline = average.toDouble(), labelTop = null,
            ),
        )
    }

    /**
     * The average's own icon [icon] after the [main] ones, which stand on its line. It comes closer
     * to them where a large average, [size] px, needs the room.
     */
    private fun beside(
        main: List<DrawOp.Icon>,
        icon: DrawOp.Icon,
        size: Int,
        pair: FieldPlan,
        spec: FieldSpec,
        le: LayoutEnv,
    ): DrawOp.Icon {
        val last = main.lastOrNull() ?: return icon
        val cell = spec.cell
        val x = HeaderLayout.iconX(cell, main.map { it.id } + icon.id, main.size, spec.style, le)
        val most = cell.inkRight - width(size, pair, spec, le) - AFTER_ICONS - width(icon, le)
        val asName = spec.style.averageAsName && icon.role == ColourRole.Secondary
        return level(icon, last, spec, le).copy(
            x = min(x, max(most, last.x + LEAST_STEP * last.box)),
            role = if (asName) ColourRole.NameIcon else icon.role,
        )
    }

    /**
     * The size of the average's number beside both icons, the [main] ones and its [own]: that of
     * the next card's second value, a little smaller where they would touch. So it is for the wide
     * digits of the narrow face at the largest sizes, and for a fourth digit.
     */
    private fun sizeBeside(
        main: List<DrawOp.Icon>,
        own: DrawOp.Icon?,
        pair: FieldPlan,
        spec: FieldSpec,
        le: LayoutEnv,
    ): Int {
        val last = main.lastOrNull()
        if (last == null || own == null) return pair.fit.second
        val end = last.x + LEAST_STEP * last.box + width(own, le) + LEAST_AFTER
        return (pair.fit.second downTo 1).firstOrNull { size ->
            end <= spec.cell.inkRight - width(size, pair, spec, le)
        } ?: pair.fit.second
    }

    /** The average's number at [size] px on [line], ending where that of the [pair] does. */
    private fun smaller(
        size: Int,
        line: Double,
        pair: FieldPlan,
        spec: FieldSpec,
        role: ColourRole,
        le: LayoutEnv,
    ): List<DrawOp> {
        fun place(size: Int, right: Double) = ValueRun.place(
            checkNotNull(pair.fit.secondText), size, Anchor.INK_RIGHT, right, line, role, le,
            RunBold.second(spec.style, size), font = fontOf(pair),
        )
        fun first(ops: List<DrawOp>, of: ColourRole) =
            ops.filterIsInstance<DrawOp.Glyph>().first { it.role == of }.x
        val right = first(pair.ops, ColourRole.Secondary) - first(place(pair.fit.second, 0.0), role)
        return place(size, right)
    }

    /**
     * How wide the average's number is at [size] px: as one of three digits, so that nothing moves
     * as it counts, or as a longer one is.
     */
    private fun width(size: Int, pair: FieldPlan, spec: FieldSpec, le: LayoutEnv): Double {
        val font = fontOf(pair)
        val bold = RunBold.second(spec.style, size)
        return bold.stroke / 2 + listOf(THREE, pair.fit.secondText.orEmpty()).maxOf {
            ValueRun.em(it, le, font = font) * size +
                ValueRun.lead(it, size, compact = false, le, bold, font)
        }
    }

    /**
     * How wide the average's [icon] is with its mark. Power has the room of the wider one of heart
     * rate, so the icons of a row stand alike.
     */
    private fun width(icon: DrawOp.Icon, le: LayoutEnv): Double = icon.box +
        listOf(icon.id, HeaderIconIds.AC_AVG_TIPS_HEART)
            .maxOf { NameLines.legendPx(it, icon.box, le) }

    private fun fontOf(pair: FieldPlan): SecondaryFont =
        if (faceOf(pair) == Face.LABEL) SecondaryFont.NARROW else SecondaryFont.VALUE

    /** Whether this is a part of the average's number, drawn in [role]. */
    private fun DrawOp.isOfTheAverage(role: ColourRole): Boolean =
        this is DrawOp.Glyph && this.role == role || this is DrawOp.Box && this.role == role ||
            this is DrawOp.Poly && this.role == role

    /** The face of the average's number: it is drawn in the main value's or in the name's. */
    private fun faceOf(pair: FieldPlan): Face? = pair.ops.filterIsInstance<DrawOp.Glyph>()
        .firstOrNull { it.role == ColourRole.Secondary }?.face

    /** The digits' height in em of the average's face. */
    private fun digitHeight(pair: FieldPlan, le: LayoutEnv): Double {
        val type = le.tokens.type
        return if (faceOf(pair) == Face.LABEL) {
            type.label.capsRatio
        } else {
            type.number.digitHeight
        }
    }

    /** [icon] on the line of the icon [beside], its shape on the same middle. */
    private fun level(
        icon: DrawOp.Icon,
        beside: DrawOp.Icon,
        spec: FieldSpec,
        le: LayoutEnv,
    ): DrawOp.Icon {
        val middle = beside.y + NameLines.shapeOffset(spec.cell, beside.id, le)
        return icon.copy(y = middle - NameLines.shapeOffset(spec.cell, icon.id, le))
    }

    /** [op] of the pair in its new place: the average [up] and in [role], no icon and no name. */
    private fun moved(op: DrawOp, role: ColourRole, up: Double): DrawOp? =
        if (op is DrawOp.Icon) {
            null
        } else if (op is DrawOp.Line) {
            op.takeIf { it.role != ColourRole.Name }
        } else if (op is DrawOp.Glyph && op.role == ColourRole.Secondary) {
            op.copy(baseline = op.baseline - up, role = role)
        } else if (op is DrawOp.Box && op.role == ColourRole.Secondary) {
            op.copy(t = op.t - up, b = op.b - up, role = role)
        } else {
            op
        }
}

package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.ICON_UNITS
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.TapIcon
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.TapSign
import com.alex.karoo.doppio.app.core.field.iconDrop
import com.alex.karoo.doppio.app.core.field.isZone
import com.alex.karoo.doppio.app.core.math.JsMath
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Where a field's tap icon stands ([TapMark], KE-167): as large as the header's icons and in the
 * box column of the first of them, so the two share one vertical middle.
 *
 * - Header: in the bottom left corner, its ink ending on the main digits' line.
 * - Baseline, whose second value has that corner: under the icons, over the second value. Where
 *   a bar of the rider's zones stands there ([BarPlace.underIcons]): third in the row of the
 *   icons, its ink in the middle of the same line (KE-206). [BaselineLayout] lays the name out
 *   beside it then, as beside any icon: a long one gets smaller.
 *
 * Its place follows from the cell and the style, never from the values, so it keeps still while
 * they tick. It takes room from no value: where they leave it none, it is left out.
 */
internal object TapIconPlace {
    /** The least clear px between the icon's ink and any other. */
    private const val CLEAR = 3.0

    /** Baseline: the clear px under the icons, as a share of an icon's box, at most. */
    private const val UNDER_ICONS = 1.0 / 3

    /** Where the ink of a header icon ends in its box, marks left out, in [ICON_UNITS]. */
    private const val ICONS_BOTTOM = 34.0

    /** The usual second value of a Baseline pair: half the main. */
    private const val SECOND_SHARE = 0.5

    /** [plan] with the tap icon of [spec], or as it is. A field without a value takes none. */
    fun add(plan: FieldPlan, spec: FieldSpec, le: LayoutEnv): FieldPlan {
        val mark = spec.tapIcon ?: return plan
        val values = spec.content as? FieldContent.Values ?: return plan
        if (spec.env.extra != null) return plan
        val icon = place(mark, plan, spec, values, le) ?: return plan
        return plan.copy(ops = plan.ops + drawn(mark, icon))
    }

    /** [icon] with the sign of [mark] (KE-216), which never moves it. */
    private fun drawn(mark: TapIcon, icon: DrawOp.Icon): List<DrawOp.Icon> = when (mark.sign) {
        TapSign.NONE -> listOf(icon)
        TapSign.DOT -> listOf(icon, icon.copy(id = TapMark.DOT, role = ColourRole.RecordDot))
        TapSign.DONE -> listOf(icon.copy(id = TapMark.DONE))
        TapSign.WARNING -> listOf(
            icon.copy(id = TapMark.WARNING, role = ColourRole.Warning),
            icon.copy(id = TapMark.WARNING_INK, role = ColourRole.WarningInk),
        )
    }

    private fun place(
        mark: TapIcon,
        plan: FieldPlan,
        spec: FieldSpec,
        values: FieldContent.Values,
        le: LayoutEnv,
    ): DrawOp.Icon? {
        val icons = plan.ops.filterIsInstance<DrawOp.Icon>()
        val first = icons.firstOrNull() ?: return null
        val cell = spec.cell
        val scale = first.box / ICON_UNITS
        val ink = TapMark.inkOf(mark.id)
        val header = spec.style.layout == Layout.HEADER
        val barUnder = !header && values.bar != null &&
            plan.ops.any { it is DrawOp.Box && it.role.isZone }
        val rules = spec.style.secondaryRules
        val icon = DrawOp.Icon(
            id = mark.id,
            x = if (barUnder) icons.last().x + first.box + rules.iconPairGap else first.x,
            y = when {
                header -> JsMath.round(cell.baseline - ink.bottom * scale).toDouble()
                barUnder -> NameLines.iconY(cell, shift = rules.iconDrop(cell.m, Layout.BASELINE))
                else -> underIcons(spec, first, ink, le)
            },
            box = first.box,
            role = ColourRole.TapIcon(mark.colour),
        )
        val room = Bounds(
            l = icon.x + ink.left * scale - CLEAR,
            t = icon.y + ink.top * scale - CLEAR,
            r = icon.x + ink.right * scale + CLEAR,
            b = icon.y + ink.bottom * scale + CLEAR,
        )
        return icon.takeIf { plan.ops.none { op -> room.meets(bounds(op, le)) } }
    }

    /**
     * Baseline: the top of the box, its ink a third of an icon's box under the icons' ink, or in
     * the middle between them and the usual second value where that is closer. A larger Secondary
     * size pushes it up, as far as the tallest second value there needs, whatever this one is: so
     * it keeps still when a value goes and comes back. A first icon whose marks reach further
     * down pushes it down. Each only as far as [CLEAR] asks.
     */
    private fun underIcons(
        spec: FieldSpec,
        first: DrawOp.Icon,
        ink: TapMark.Ink,
        le: LayoutEnv,
    ): Double {
        val cell = spec.cell
        val scale = first.box / ICON_UNITS
        val iconsEnd = first.y + NameLines.shapeOffset(cell, first.id, le) + ICONS_BOTTOM * scale
        val digits = le.tokens.type.number.digitHeight * SECOND_SHARE * cell.m.valueSize
        val free = cell.baseline - digits - iconsEnd - (ink.bottom - ink.top) * scale
        val gap = max(CLEAR, min(first.box * UNDER_ICONS, free / 2))
        val y = JsMath.round(iconsEnd + gap - ink.top * scale).toDouble()
        // Beside words in the main's place the second value stands on their line.
        val line = min(cell.baseline, EmptyLayout.baseline(cell, le))
        val second = line - BaselineLayout.secondReach(cell, spec.style, le)
        val lowest = floor(second - CLEAR - ink.bottom * scale)
        val marksEnd = first.y + (le.iconInk.of(first.id)?.bottom ?: ICON_UNITS) * scale
        val highest = ceil(marksEnd + CLEAR - ink.top * scale)
        return max(highest, min(y, lowest))
    }

    private class Bounds(val l: Double, val t: Double, val r: Double, val b: Double) {
        fun meets(o: Bounds): Boolean = l < o.r && o.l < r && t < o.b && o.t < b
    }

    /**
     * What [op] takes, the same for any digits: a glyph its advance box, as high as a digit or
     * its own ink. A second value counts from the cell's left edge: how far left it starts
     * changes as it ticks. An op that no value draws (an arc, a stroke) counts as everywhere.
     */
    private fun bounds(op: DrawOp, le: LayoutEnv): Bounds =
        if (op is DrawOp.Glyph) {
            val box = le.metrics.text(op.face, op.size, op.ch.toString())
            val zero = le.metrics.text(op.face, op.size, "0")
            val outline = op.stroke / 2
            Bounds(
                l = left(op.role, op.x - outline),
                t = op.baseline - (max(box.ascent, zero.ascent) + outline) * op.scaleY,
                r = op.x + box.advance + outline,
                b = op.baseline + (max(box.descent, zero.descent) + outline) * op.scaleY,
            )
        } else if (op is DrawOp.Line) {
            val box = le.metrics.text(op.face, op.size, op.text)
            val capitals = le.metrics.text(op.face, op.size, "H").ascent
            Bounds(
                l = left(op.role, op.x),
                t = op.baseline - max(box.ascent, capitals),
                r = op.x + box.advance,
                b = op.baseline + box.descent,
            )
        } else if (op is DrawOp.Icon) {
            val scale = op.box / ICON_UNITS
            val ink = le.iconInk.of(op.id)
            Bounds(
                l = op.x,
                t = op.y + (ink?.top ?: 0.0) * scale,
                r = op.x + max(ICON_UNITS, le.iconInk.widthOf(op.id) ?: 0.0) * scale,
                b = op.y + (ink?.bottom ?: ICON_UNITS) * scale,
            )
        } else if (op is DrawOp.Box) {
            Bounds(left(op.role, op.l), op.t, op.r, op.b)
        } else if (op is DrawOp.Poly) {
            val xs = op.pts.filterIndexed { i, _ -> i % 2 == 0 }
            val ys = op.pts.filterIndexed { i, _ -> i % 2 == 1 }
            Bounds(left(op.role, xs.min()), ys.min(), xs.max(), ys.max())
        } else {
            EVERYWHERE
        }

    private fun left(role: ColourRole, x: Double): Double {
        val second = role == ColourRole.Secondary || role.isZone
        return if (second) 0.0 else x
    }

    private val EVERYWHERE = Bounds(
        l = Double.NEGATIVE_INFINITY,
        t = Double.NEGATIVE_INFINITY,
        r = Double.POSITIVE_INFINITY,
        b = Double.POSITIVE_INFINITY,
    )
}

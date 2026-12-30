package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.iconDrop
import kotlin.math.max

/**
 * The fallback plan, for a field whose own plan failed: the name on one line by Best fit, the
 * main alone at its alone size. No second value, no extra, and no setting of the style but two:
 * Bold main value, which a style always holds at a step that can be drawn, with where its outline
 * ends ([baselineMainRight]), and the layout, which says how low the icons stand ([iconDrop]).
 *
 * It asks no layout object that fits a pair and keeps no fit, so a fault there does not reach it.
 * Words stay where the field without data has them. The unset tile is the same tile.
 */
internal object SafePlan : FieldLayout {
    override fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan =
        when (val content = spec.content) {
            is FieldContent.Unset -> unset(spec, le)
            is FieldContent.Values -> alone(spec, content, le)
            is FieldContent.Cards -> throw IllegalArgumentException("SafePlan plans one card")
        }

    /** The tile's name has no short form: under Shorten it is fitted as Best fit does. */
    private fun unset(spec: FieldSpec, le: LayoutEnv): FieldPlan =
        EmptyLayout.plan(
            spec.copy(style = spec.style.copy(longNames = LongNames.SHORTEN)),
            le,
        )

    private fun alone(spec: FieldSpec, values: FieldContent.Values, le: LayoutEnv): FieldPlan {
        val cell = spec.cell
        val role = iconRole(values)
        val header = NameLines.header(
            cell = cell,
            name = values.name,
            icons = values.icons.map { HeaderIcon(it, role) },
            options = nameOptions(cell, spec.style, le),
            le = le,
            nameRole = if (values.second == null) ColourRole.Text else ColourRole.Name,
        )
        val text = when (val main = values.main) {
            is MainText.Text -> main.text
            MainText.Dashes -> DASHES
            is MainText.Words -> {
                val words = EmptyLayout.wordsOp(main.text, cell, le)
                return plan(spec, header, listOf(words), size = 0)
            }
        }
        // A cell too narrow for its insets still gets a size that can be drawn.
        val size = max(1, ValueRun.aloneSize(cell, text, le) { baselineMainReach(spec.style, it) })
        val ops = ValueRun.place(
            text = text,
            size = size,
            anchor = Anchor.RIGHT,
            x = cell.baselineMainRight(spec.style, size),
            baseline = cell.baseline.toDouble(),
            role = BarPlace.mainRole(values, spec.style),
            le = le,
            bold = RunBold.main(spec.style, size),
        )
        return plan(spec, header, ops, size)
    }

    private const val DASHES = "--"

    /** How the fallback plan lays its name out: best fit, never past the cell. */
    internal fun nameOptions(cell: Cell, style: FieldStyle, le: LayoutEnv): HeaderOptions {
        val rules = style.secondaryRules
        return HeaderOptions(
            NameMode.BEST_FIT,
            rules.iconPairGap,
            noOverflow = true,
            iconShift = rules.iconDrop(cell.m, style.layout),
            iconDx = NameLines.inkDx(cell, rules, le),
            byShape = true,
        )
    }

    /** As in the field's own plan: a pair without its second value does not turn into a single. */
    private fun iconRole(values: FieldContent.Values): ColourRole {
        val main = values.main
        return when {
            main is MainText.Text && !main.live -> ColourRole.IdleIcon
            values.second == null -> ColourRole.SingleIcon
            else -> ColourRole.MainIcon
        }
    }

    private fun plan(spec: FieldSpec, header: Header, main: List<DrawOp>, size: Int): FieldPlan =
        FieldPlan(
            w = spec.cell.m.w,
            h = spec.cell.m.h,
            ops = header.ops + main,
            fit = FitInfo(
                main = size,
                second = 0,
                secondText = null,
                step = 0,
                stepDown = 0,
                name = header.name.text,
                nameSize = header.name.size,
                sameSize = null,
                cellExact = spec.cell.exact,
                secondBaseline = null,
                labelTop = null,
                iconY = null,
            ),
            headerBandPx = 0,
        )
}

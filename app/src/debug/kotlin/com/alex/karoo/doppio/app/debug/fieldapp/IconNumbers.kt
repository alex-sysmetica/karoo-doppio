package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.field.MarkKind
import com.alex.karoo.doppio.app.field.PartGap
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * One line of an icon card's measurements: [name], then [value], the gap in units, which the
 * page sets apart, then [rest]. [text] is the whole line: "Bar 2.8 · 3.5 px at 36, 2.6 at 33,
 * 3 at 29", "Inside 3 at least".
 */
data class GapLine(val name: String, val value: String, val rest: String) {
    val text: String get() = "$name $value$rest"
}

/**
 * How the Icons page writes its numbers and the gaps measured between an icon's parts: every
 * number of the page, on the sheets, the cards and the tables, goes through [fmt].
 */
object IconNumbers {
    /** The minus sign the page writes (U+2212), not a hyphen. */
    const val MINUS = '\u2212'

    /** The name of the line of the gaps inside a shape. */
    const val INSIDE = "Inside"

    /**
     * [v] to at most [decimals] decimals, its trailing zeros and a lone point dropped, a minus
     * written as [MINUS]: 2.84, 2.5, 3, 100, −1. It is rounded half away from zero on the exact
     * value the Double holds, so 1.005 gives 1 and 30.75 gives 30.8 at one decimal.
     *
     * A value that rounds to zero is 0, never −0 or 0.0, on every platform: zero is told by its
     * sign and the zeros are cut from the text, so nothing hangs on what a platform's
     * `BigDecimal.stripTrailingZeros` does with a zero.
     */
    fun fmt(v: Double, decimals: Int = 2): String {
        require(v.isFinite()) { "no number to write: $v" }
        require(decimals >= 0) { "no number of decimals: $decimals" }
        val rounded = BigDecimal(v).setScale(decimals, RoundingMode.HALF_UP)
        if (rounded.signum() == 0) return "0"
        val plain = rounded.toPlainString()
        val text = if ('.' in plain) plain.trimEnd('0').trimEnd('.') else plain
        return text.replace('-', MINUS)
    }

    /** The name of a mark in the measurements. */
    fun markName(kind: MarkKind): String = when (kind) {
        MarkKind.TRIANGLE -> "Triangle"
        MarkKind.BAR -> "Bar"
        MarkKind.BADGE -> "Lap badge"
        MarkKind.CHECK -> "Check"
        MarkKind.TARGET -> "Target"
        MarkKind.ARROW -> "Arrow"
        MarkKind.NUMBER -> "Number sign"
    }

    /**
     * The measurements of an icon from its [gaps]: one line per mark, in their order, with the gap
     * in units to one decimal and the clear pixels at each of [PartGap.SIZES], largest first; then
     * one line of the smallest gap inside the shape, "at least" when there are several. No line
     * for an icon without gaps.
     */
    fun gapLines(gaps: List<PartGap>): List<GapLine> {
        val marks = gaps.mapNotNull { gap ->
            gap.kind?.let { kind -> GapLine(markName(kind), fmt(gap.units, 1), pixels(gap)) }
        }
        val inside = gaps.filter { it.inside }
        val least = inside.minOfOrNull { it.units } ?: return marks
        return marks + GapLine(INSIDE, fmt(least, 1), if (inside.size > 1) " at least" else "")
    }

    /** " · 3.5 px at 36, 2.6 at 33, 3 at 29", the sizes with a number only; empty for none. */
    private fun pixels(gap: PartGap): String {
        val sizes = PartGap.SIZES.mapNotNull { size -> gap.pxAt(size)?.let { fmt(it, 1) to size } }
        if (sizes.isEmpty()) return ""
        return " · " + sizes.mapIndexed { index, (px, size) ->
            if (index == 0) "$px px at $size" else "$px at $size"
        }.joinToString(", ")
    }
}

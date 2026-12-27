package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.HeaderRules.FULL_FLOOR
import com.alex.karoo.doppio.app.core.field.layout.HeaderRules.FULL_PITCH
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * What a ride field shows while its first frame is still being made (KE-198): grey shapes where
 * its icons, its name and its values will stand, and no text. Rounded tiles for the icons, a
 * line for the name and a block for each of two digits of a value, their corners a little round.
 * What belongs to the main value is darker, what belongs to the second one paler.
 *
 * It is worked out from the cell's own numbers and the style's sizes. It measures no text and
 * asks no `FieldEngine`, as those are what a late field waits for. So it says where the parts
 * will be, not how wide this name or this number is, and a value whose text makes it smaller
 * than its style does is drawn smaller than its blocks.
 *
 * The greys are the text colour thinned out: they come out grey on a light and on a dark page.
 */
object WaitingPlan {
    /** The shapes of a field in [style] in the cell [m], with a [second] value or without. */
    fun of(m: CellMetrics, style: FieldStyle, second: Boolean, tokens: FieldTokens): FieldPlan =
        Shapes(m, style, tokens).run {
            when {
                !second -> single()
                style.layout == Layout.HEADER -> header()
                else -> baseline()
            }
        }

    private class Shapes(
        private val m: CellMetrics,
        private val style: FieldStyle,
        private val tokens: FieldTokens,
    ) {
        private val digitHeight = tokens.type.number.digitHeight
        private val rules = style.secondaryRules

        /** The two sizes the style's steps count from ([SecondaryRules]). */
        private val s0 = (m.caps / digitHeight).roundToInt()
        private val sMax = (m.valueSize / 2.0).roundToInt()

        /** Where the name's and the values' ink ends, and the row under the main digits. */
        private val right = m.w - m.rightInset
        private val floor = m.digitsBottom + 1

        fun single(): FieldPlan {
            val row = m.capsTop1 + m.caps / 2
            return plan(
                head = listOf(icon(0, row, MAIN), name(row)),
                main = digits(right, floor, digitPx(m.valueSize), MAIN),
            )
        }

        /** The icons side by side, and both values on one line. */
        fun baseline(): FieldPlan {
            val row = m.capsTop1 + m.caps / 2
            val mainFirst = style.iconOrder == IconOrder.MAIN_FIRST
            val share = rules.baselineShare(style.secondarySize, s0, sMax, m.valueSize)
            val tall = digitPx(m.valueSize)
            val gap = rules.baselineGap(m.valueSize, tokens).roundToInt()
            val beside = right - digitsPx(tall) - gap
            return plan(
                head = listOf(
                    icon(0, row, if (mainFirst) MAIN else SECOND),
                    icon(1, row, if (mainFirst) SECOND else MAIN),
                    name(row),
                ),
                main = digits(right, floor, tall, MAIN),
                beside = digits(beside, floor, (tall * share).roundToInt(), SECOND),
            )
        }

        /**
         * Two rows over the main value, the name's and the second value's, each with its icon.
         * The lower one stands halfway between the upper one and the main digits.
         */
        fun header(): FieldPlan {
            val above = style.line == Line.ABOVE && style.longNames != LongNames.WRAP
            val step = style.secondarySize
            // A second value too large beside the main one gets smaller, down to its Default.
            val sizes = (step downTo min(step, 0)).map { rules.second(it, s0, sMax) }
            val small = sizes.map(::digitPx).let { all ->
                all.firstOrNull { mainTall(it) >= FULL_FLOOR * it } ?: all.last()
            }
            val tall = mainTall(small)
            val rows = Rows(above, small)
            val even = (rows.top + rows.upper + floor - tall - rows.lower) / 2
            val lower = even.coerceIn(rows.least, rows.least + SPOT_RANGE)

            val names = (if (above) lower else rows.top) + m.caps / 2
            val seconds = (if (above) rows.top else lower) + small
            val secondIcon = if (above) rows.top + small / 2 else names + iconPitch()
            return plan(
                head = listOf(icon(0, names, MAIN), icon(0, secondIcon, SECOND), name(names)) +
                    digits(right, seconds, small, SECOND),
                main = digits(right, floor, tall, MAIN),
            )
        }

        /**
         * Header's two rows with a second value of [small] px [above] the name or below it: their
         * heights, the [top] of the upper one and the first place of the lower one, [least].
         */
        private inner class Rows(above: Boolean, small: Int) {
            private val line1 = m.capsTop2?.first() ?: m.capsTop1
            private val line2 =
                m.capsTop2?.last() ?: (line1 + (m.labelSize * FULL_PITCH).roundToInt())
            val upper = if (above) small else m.caps
            val lower = if (above) m.caps else small

            /** The px between the two rows, and at least between the lower one and the main. */
            val gap = line2 - line1 - m.caps

            /** The upper row's icon, taller than its digits, keeps clear of the card's top. */
            val top = max(line1, TOP_CLEAR + tile / 2 - m.iconDy.roundToInt() - upper / 2)

            /** Two icons never touch: under a small second value the name goes lower. */
            val least = top + max(
                upper + gap, if (above) (upper - lower) / 2 + tile + ROW_CLEAR else 0,
            )
        }

        /**
         * How tall Header's main digits are over a second value of [small] px: their share of the
         * cell's own size, or what the room under both rows lets them be. The same whichever row
         * the second value is in ([SecondaryRules.linesAlike]).
         */
        private fun mainTall(small: Int): Int {
            val own = (digitPx(m.valueSize) * rules.mainShare(style.secondarySize)).roundToInt()
            return listOf(true, false).minOf {
                Rows(above = it, small).run { min(own, floor - least - lower - gap) }
            }
        }

        /**
         * The [head] keeps its size in a row that gets lower, as a frame's does: it is the
         * plan's band. None where the [main] digits reach up beside the second icon, as a cut
         * would go through one of them.
         */
        private fun plan(
            head: List<DrawOp.Box>,
            main: List<DrawOp.Box>,
            beside: List<DrawOp.Box> = emptyList(),
        ): FieldPlan {
            val end = head.maxOf { it.b }
            val band = if (main.minOf { it.t } < end) 0 else end.toInt()
            return FieldPlan(m.w, m.h, head + beside + main, FitInfo.NONE, band)
        }

        /** The tile of the icon in box [i] of the line [row], as low as the cell's icons are. */
        private fun icon(i: Int, row: Int, alpha: Double): DrawOp.Box {
            // An icon's ink starts as far from the left edge as the name ends from the right one.
            val l = m.rightInset + i * (m.iconBox + rules.iconPairGap).roundToInt()
            return box(l, row + m.iconDy.roundToInt() - tile / 2, tile, tile, alpha, TILE_ROUND)
        }

        private val tile = (m.iconBox * TILE).roundToInt()

        /** Header: from one icon's middle to that of the icon under it. */
        private fun iconPitch(): Int = (m.iconBox * ICON_PITCH).roundToInt() + ROW_CLEAR

        /** The name's line, at the right end of the line [row]. */
        private fun name(row: Int): DrawOp.Box {
            val w = (m.caps * NAME_WIDE).roundToInt()
            val h = (m.caps * NAME_TALL).roundToInt()
            return box(right - w, row - h / 2, w, h, SECOND)
        }

        /** Two blocks of [tall] px that end at [right] and stand on [bottom]. */
        private fun digits(right: Int, bottom: Int, tall: Int, alpha: Double): List<DrawOp.Box> {
            val w = digitWide(tall)
            val top = bottom - tall
            return listOf(
                box(right - digitsPx(tall), top, w, tall, alpha),
                box(right - w, top, w, tall, alpha),
            )
        }

        /** How tall a digit of a text of [size] px is. */
        private fun digitPx(size: Int): Int = (size * digitHeight).roundToInt()
    }

    private fun digitsPx(tall: Int): Int = 2 * digitWide(tall) + digitGap(tall)

    private fun digitWide(tall: Int): Int = (tall * DIGIT_WIDE).roundToInt()

    private fun digitGap(tall: Int): Int = max(2, (tall * DIGIT_GAP).roundToInt())

    /** On whole px, so its edges are sharp. [round]: its corner radius in its shorter sides. */
    private fun box(
        l: Int,
        t: Int,
        w: Int,
        h: Int,
        alpha: Double,
        round: Double = ROUND,
    ): DrawOp.Box = DrawOp.Box(
        l = l.toDouble(),
        t = t.toDouble(),
        r = (l + w).toDouble(),
        b = (t + h).toDouble(),
        radius = min(w, h) * round,
        role = ColourRole.Text,
        alpha = alpha,
    )

    /** How much of the text colour the main value's shapes have, and the paler ones. */
    private const val MAIN = 0.24
    private const val SECOND = 0.14

    /** The corner radius of the name's line and of a digit, in the shorter side. */
    private const val ROUND = 0.15

    /** A tile's side in icon boxes, and its corner radius in sides. */
    private const val TILE = 0.78
    private const val TILE_ROUND = 0.25

    /** The name's line, in heights of its capitals. */
    private const val NAME_WIDE = 3.4
    private const val NAME_TALL = 0.7

    /** A digit's width and the gap after it, in its height. */
    private const val DIGIT_WIDE = 0.56
    private const val DIGIT_GAP = 0.09

    // Header's own distances, as `HeaderLayout` has them.

    /** The tallest icon in icon boxes, and the px between two rows of icons. */
    private const val ICON_PITCH = 0.89
    private const val ROW_CLEAR = 3
    private const val TOP_CLEAR = 6

    /** How far down the lower row may move to be in the middle. */
    private const val SPOT_RANGE = 60
}

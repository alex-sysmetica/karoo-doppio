package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.HeaderRules.FULL_FLOOR
import com.alex.karoo.doppio.app.core.field.layout.HeaderRules.FULL_PITCH
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * What a ride field shows while its first frame is still being made (KE-198): the name the Karoo
 * has over the field until then, and grey shapes where its icons and its values will stand.
 * Rounded tiles for the icons and a block for each of two digits of a value, their corners a
 * little round. What belongs to the main value is darker, what belongs to the second one paler.
 *
 * The name is where the Karoo writes it in every style, so it stays as it is when the shapes come.
 * That is its place with the values on the right, the one alignment a field is drawn in.
 *
 * In Header the rows make room for that name, which the frame does not have. The second value is
 * under it on either line of the style, and in a half-width cell the main digits are smaller than
 * the frame's.
 *
 * It is worked out from the cell's own numbers, the style's sizes and the width of that name. It
 * asks no `FieldEngine`, as that is what a late field waits for. So it says where the values will
 * be, not how wide this number is, and a value whose text makes it smaller than its style does
 * is drawn smaller than its blocks.
 *
 * The greys are the text colour thinned out: they come out grey on a light and on a dark page.
 */
object WaitingPlan {
    /**
     * The shapes of a field in [style] in the cell [m], with a [second] value or without, and the
     * [name] as the Karoo writes it, measured with [metrics].
     */
    fun of(
        m: CellMetrics,
        style: FieldStyle,
        second: Boolean,
        name: String,
        metrics: FieldMetrics,
        tokens: FieldTokens,
    ): FieldPlan =
        Shapes(m, style, nameOp(m, name, metrics), tokens).run {
            when {
                !second -> single()
                style.layout == Layout.HEADER -> header()
                else -> baseline()
            }
        }

    /**
     * [name] as the Karoo's own header has it: on one line in its label's font and size, on whole
     * pixels, its advance box and not its ink ending [NAME_INSET] px from the cell's edge.
     */
    private fun nameOp(m: CellMetrics, name: String, metrics: FieldMetrics): DrawOp.Line {
        val size = m.labelSize.toDouble()
        val wide = metrics.text(Face.LABEL, size, name).advance.roundToInt()
        return DrawOp.Line(
            text = name,
            x = (m.w - NAME_INSET - wide).toDouble(),
            baseline = (m.capsTop1 + m.caps).toDouble(),
            size = size,
            face = Face.LABEL,
            role = ColourRole.Text,
        )
    }

    private class Shapes(
        private val m: CellMetrics,
        private val style: FieldStyle,
        private val name: DrawOp.Line,
        private val tokens: FieldTokens,
    ) {
        private val digitHeight = tokens.type.number.digitHeight
        private val rules = style.secondaryRules

        /** The two sizes the style's steps count from ([SecondaryRules]). */
        private val s0 = (m.caps / digitHeight).roundToInt()
        private val sMax = (m.valueSize / 2.0).roundToInt()

        /** The middle of the name's line. */
        private val row = m.capsTop1 + m.caps / 2

        /** Where the values' ink ends, and the row under the main digits. */
        private val right = m.w - m.rightInset
        private val floor = m.digitsBottom + 1

        fun single(): FieldPlan = plan(
            head = listOf(icon(0, row, MAIN)),
            main = digits(right, floor, digitPx(m.valueSize), MAIN),
        )

        /** The icons side by side, and both values on one line. */
        fun baseline(): FieldPlan {
            val mainFirst = style.iconOrder == IconOrder.MAIN_FIRST
            val share = rules.baselineShare(style.secondarySize, s0, sMax, m.valueSize)
            val tall = digitPx(m.valueSize)
            val gap = rules.baselineGap(m.valueSize, tokens).roundToInt()
            val beside = right - digitsPx(tall) - gap
            return plan(
                head = listOf(
                    icon(0, row, if (mainFirst) MAIN else SECOND),
                    icon(1, row, if (mainFirst) SECOND else MAIN),
                ),
                main = digits(right, floor, tall, MAIN),
                beside = digits(beside, floor, (tall * share).roundToInt(), SECOND),
            )
        }

        /**
         * Two rows over the main value, each with its icon: the name's, and the second value's
         * halfway between it and the main digits. The second value is under the name on either
         * line of the style: above it there is no room, as the name keeps the Karoo's place.
         */
        fun header(): FieldPlan {
            val step = style.secondarySize
            // A second value too large beside the main one gets smaller, down to its Default.
            val sizes = (step downTo min(step, 0)).map { rules.second(it, s0, sMax) }
            val small = sizes.map(::digitPx).let { all ->
                all.firstOrNull { mainTall(it) >= FULL_FLOOR * it } ?: all.last()
            }
            val tall = mainTall(small)
            val even = (m.capsTop1 + m.caps + floor - tall - small) / 2
            val top = even.coerceIn(under, under + SPOT_RANGE)
            return plan(
                head = listOf(icon(0, row, MAIN), icon(0, row + iconPitch(), SECOND)) +
                    digits(right, top + small, small, SECOND),
                main = digits(right, floor, tall, MAIN),
            )
        }

        /** Header: the px between two rows, those of the cell's two label lines. */
        private val rowGap = m.capsTop2?.let { it.last() - it.first() - m.caps }
            ?: ((m.labelSize * FULL_PITCH).roundToInt() - m.caps)

        /** Header: the first place for the top of the row under the name. */
        private val under = m.capsTop1 + m.caps + rowGap

        /**
         * How tall Header's main digits are over a second value of [small] px: their share of the
         * cell's own size, or what the room under both rows lets them be.
         */
        private fun mainTall(small: Int): Int {
            val own = (digitPx(m.valueSize) * rules.mainShare(style.secondarySize)).roundToInt()
            return min(own, floor - under - small - rowGap)
        }

        /**
         * The name and the [head] keep their size in a row that gets lower, as a frame's do: they
         * are the plan's band. Where the [main] digits reach up beside the second icon a cut there
         * would go through them, and the band is the name's row alone.
         */
        private fun plan(
            head: List<DrawOp.Box>,
            main: List<DrawOp.Box>,
            beside: List<DrawOp.Box> = emptyList(),
        ): FieldPlan {
            val shapes = head + beside + main
            val row = max(head.first().b, name.baseline + 1)
            val band = listOf(max(head.maxOf { it.b }, row), row)
                .firstOrNull { cut -> shapes.none { it.t < cut && cut < it.b } } ?: 0.0
            return FieldPlan(m.w, m.h, listOf(name) + shapes, FitInfo.NONE, band.toInt())
        }

        /** The tile of the icon in box [i] of the line [row], as low as the cell's icons are. */
        private fun icon(i: Int, row: Int, alpha: Double): DrawOp.Box {
            // An icon's ink starts as far from the left edge as the values end from the right one.
            val l = m.rightInset + i * (m.iconBox + rules.iconPairGap).roundToInt()
            return box(l, row + m.iconDy.roundToInt() - tile / 2, tile, tile, alpha, TILE_ROUND)
        }

        private val tile = (m.iconBox * TILE).roundToInt()

        /** Header: from one icon's middle to that of the icon under it. */
        private fun iconPitch(): Int = (m.iconBox * ICON_PITCH).roundToInt() + ROW_CLEAR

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

    /** The corner radius of a digit, in its shorter side. */
    private const val ROUND = 0.15

    /** A tile's side in icon boxes, and its corner radius in sides. */
    private const val TILE = 0.78
    private const val TILE_ROUND = 0.25

    /** From the end of the Karoo's own name to the cell's right edge, in px. */
    private const val NAME_INSET = 8

    /** A digit's width and the gap after it, in its height. */
    private const val DIGIT_WIDE = 0.56
    private const val DIGIT_GAP = 0.09

    // Header's own distances, as `HeaderLayout` has them.

    /** The tallest icon in icon boxes, and the px between two rows of icons. */
    private const val ICON_PITCH = 0.89
    private const val ROW_CLEAR = 3

    /** How far down the lower row may move to be in the middle. */
    private const val SPOT_RANGE = 60
}

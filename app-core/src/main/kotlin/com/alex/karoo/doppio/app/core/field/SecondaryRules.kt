package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.math.JsMath

/**
 * What a step of Secondary size means in px, and the least room after the second value's icon.
 * A cell gives two sizes to count from: `s0`, where the second value's digits are as tall as the
 * name's capitals, and `sMax`, half the native main. Both are in px of the value face.
 *
 * The engine reads [FieldStyle.secondaryRules]: [CURRENT] is the rider's, and the field fixtures
 * are recorded on it (KE-123). A test or the tablet field app may give others: [CURRENT] with
 * some rules changed.
 */
interface SecondaryRules {
    /** Header: the second value's size in px at [step]. */
    fun second(step: Int, s0: Int, sMax: Int): Int

    /** Header: the main's share of its native size at [step]. */
    fun mainShare(step: Int): Double

    /** The smallest share of any step: the least a main gives up for a second value's chip. */
    val leastShare: Double

    /** Baseline: the second value's share of the main at [step], in a cell of native main [n]. */
    fun baselineShare(step: Int, s0: Int, sMax: Int, n: Int): Double

    /**
     * Baseline: the room between a main of [main] px and its second value, from the main's box,
     * whatever its first digit, so the second value never moves as the main ticks. Bold adds
     * nothing to it: the outlines take from the clear ink ([BoldStroke]).
     */
    fun baselineGap(main: Int, tokens: FieldTokens): Double

    /**
     * Header: the least clear px from the second value's icon box to its text, the left edge of
     * its room. The text itself stands on the right (KE-114).
     */
    fun iconGap(tokens: FieldTokens): Int

    /**
     * The clear px between two icon boxes side by side in a row: a value's two icons, and
     * Baseline's main and second icon. The name starts that much further right.
     */
    val iconPairGap: Double

    /**
     * Baseline, in a cell with one header line: how many px under the name's centre every icon
     * stands ([iconDrop] says where). 0 stands them where the Karoo's own are.
     */
    val baselineIconDrop: Double

    /**
     * Baseline, and a single or an extra in either style (Baseline's planner draws them): whether
     * the icons' ink, on their 38-unit grid, starts as far from the card's left edge as the name
     * ends from its right edge (the cell's right inset). The icon row moves left by the
     * difference, and the line no second value starts left of moves with it.
     */
    val baselineInkAtInset: Boolean

    /**
     * Header: whether one value in one cell looks alike in every Header preset. The second value
     * takes the larger step down of both lines and the main, at that step, the smaller size; the
     * field's own line is fitted at both, so below the name the second value sits evenly between
     * the name and that main, as the name does above it. Where a line keeps a text with a "/",
     * or the average of a field with a bar of its own, only under [leastStep], each line fits
     * alone, as with the rule off.
     */
    val linesAlike: Boolean

    /**
     * Header: whether the two lines of the header stay together at the top, however much room the
     * main leaves under them: below the name the second value is level with its icon, above it the
     * name is right under. Off, the lower line sits evenly between the upper one and the main.
     */
    val linesTogether: Boolean

    /**
     * Header, where [linesTogether] is on: the text whose foot a name under a second value keeps
     * clear of, the same for every card of a row. Off, it is the second value's own.
     */
    val foot: String

    /**
     * Header: the smallest step a second value without room comes down to before it is dropped. A
     * rider's own step under it is the only one tried. A text that reaches under its line, one
     * with a "/", goes on down to [SMALLEST] (KE-207), and so does the average of a field with a
     * bar of its own, which the bar would go with (KE-223).
     */
    val leastStep: Int

    /**
     * Header: the widest a zone bar gets, in px (KE-206). It goes from the second value's icon to
     * the cell's ink edge where that is closer.
     */
    val barMost: Int

    /**
     * Header: the rules under which a main of one digit stands in the same field. Its size, the
     * largest there is, is what a zone bar's line follows, whatever the main is now (KE-206).
     */
    val ofOneDigit: SecondaryRules get() = this

    companion object {
        /** The rider's rules, −3 … 3 ([SecondarySize]). */
        val CURRENT: SecondaryRules = Current

        /** The smallest step there is. */
        internal val SMALLEST: Int = SecondarySize.entries.minOf { it.step }

        /**
         * [rules] in a card of a row (KE-201), a third narrower than the narrowest cell: a second
         * value comes down to the smallest size there is, so what fits a field is not lost here.
         * A main is as large as its digits have room, so in a high row each leaves another gap:
         * the headers stay together at the top, and the cards of a row have them level. A "/"
         * reaches under the line: [slash] says that a card of the row has one, and then every name
         * under a second value makes room for it.
         */
        fun inCard(rules: SecondaryRules, slash: Boolean = false): SecondaryRules =
            InCard(rules, if (slash) "/" else "0")

        /**
         * [rules] with a second value [by] steps smaller, and the main at the rider's own step. It
         * takes [most] of its native size at most: a main that makes room for the header would
         * grow into what a smaller second value or a lower name leaves. [bar]: [barMost], where
         * the rules allow no less. [oneDigit]: what [most] is for a main of one digit
         * ([ofOneDigit]).
         */
        fun smaller(
            rules: SecondaryRules,
            by: Int,
            most: Double = 1.0,
            bar: Int = rules.barMost,
            oneDigit: Double = most,
        ): SecondaryRules =
            if (by == 0 && most >= 1.0 && bar >= rules.barMost) rules
            else Smaller(rules, by, most, minOf(bar, rules.barMost), oneDigit)
    }

    private data class InCard(
        private val rules: SecondaryRules,
        override val foot: String,
    ) : SecondaryRules by rules {
        override val leastStep: Int = SMALLEST
        override val linesTogether: Boolean = true

        // Delegated, it would be [rules] alone, and a bar would leave the line of its icon.
        override val ofOneDigit: SecondaryRules get() = copy(rules = rules.ofOneDigit)
    }

    private data class Smaller(
        private val rules: SecondaryRules,
        private val by: Int,
        private val most: Double,
        override val barMost: Int,
        private val oneDigit: Double,
    ) : SecondaryRules by rules {
        override val ofOneDigit: SecondaryRules get() = copy(most = oneDigit)

        override fun second(step: Int, s0: Int, sMax: Int): Int = rules.second(step - by, s0, sMax)

        override fun mainShare(step: Int): Double = minOf(rules.mainShare(step), most)
    }

    /**
     * Header: Default sets the second value 15 % above `s0`, which reads as tall as the name.
     * Each plus step takes it a third of the way to `sMax`, and the main a tenth of its size
     * down; each minus step takes a tenth off Default and leaves the main whole.
     *
     * Baseline: Default sets the second value at half the main. Each plus step adds 5 % of the
     * main; each minus step takes it a third of the way down to Header's Default beside a
     * native main.
     *
     * The second value's room starts after its icon as the name does after the icons.
     */
    private object Current : SecondaryRules {
        /** Header's Default over `s0`. */
        private const val DEFAULT = 1.15

        /** Indexed by the step's distance from 0. */
        private val MAIN = listOf(1.0, 0.9, 0.8, 0.7)
        private val SMALLER = listOf(1.0, 0.9, 0.8, 0.7)
        private const val THIRDS = 3.0
        private const val STEPS = 3

        /** Baseline's Default share, and what a plus step adds to it. */
        private const val HALF = 0.5
        private const val PLUS = 0.05

        private fun default(s0: Int): Int = JsMath.round(s0 * DEFAULT)

        /** A step outside −3 … 3 counts as the nearest end. */
        private fun clamp(step: Int): Int = step.coerceIn(-STEPS, STEPS)

        override fun second(step: Int, s0: Int, sMax: Int): Int {
            val base = default(s0)
            return when (val step = clamp(step)) {
                in -STEPS..-1 -> JsMath.round(base * SMALLER[-step])
                else -> JsMath.round(base + ((sMax - base) * step) / THIRDS)
            }
        }

        override fun mainShare(step: Int): Double = MAIN[clamp(step).coerceAtLeast(0)]

        override val leastShare: Double = MAIN.last()

        override fun baselineShare(step: Int, s0: Int, sMax: Int, n: Int): Double {
            val step = clamp(step)
            if (step >= 0) return HALF + PLUS * step
            val header = default(s0).toDouble() / n
            return header + (HALF - header) * (THIRDS + step) / THIRDS
        }

        override fun iconGap(tokens: FieldTokens): Int = tokens.type.label.iconGap

        /**
         * A tenth of the main, 8 px at least (KE-105): the mock's room, a fifth of the main and
         * 12 px at least, read too wide beside LAP TIME and SPEED.
         */
        override fun baselineGap(main: Int, tokens: FieldTokens): Double =
            maxOf(GAP_MIN, GAP_RATIO * main)

        private const val GAP_MIN = 8.0
        private const val GAP_RATIO = 0.1

        /**
         * 3 px for every pair of icons, not only Baseline's two; the retired mock's boxes touched.
         */
        override val iconPairGap: Double = 3.0

        /**
         * KE-145: the average bar lies above the shape, and the heart and the mountains sit low
         * in their box, so on the name's centre their bars ended on the card's top edge. Every
         * icon moves, not only an average's: so two icons of a field stay level, and the arrows
         * on the line of the bar.
         */
        override val baselineIconDrop: Double = 2.0

        /**
         * The first icon's padding from the left edge read a bit larger than the name's from the
         * right edge; the two are now the same.
         */
        override val baselineInkAtInset: Boolean = true

        /**
         * KE-105: above or below the name changes neither the main's size nor the second value's;
         * only Secondary size does. Below the name the gap is as above it.
         */
        override val linesAlike: Boolean = true

        override val linesTogether: Boolean = false
        override val foot: String = "0"

        override val leastStep: Int = 0

        override val barMost: Int = 300
    }
}

/**
 * How many px under the name's centre the icons of a field in the style [layout] stand in the cell
 * [m]: [SecondaryRules.baselineIconDrop] in Baseline where the header has one line, else 0. Two
 * header lines leave room above the icons, and Header's marks stand beside the shape.
 */
fun SecondaryRules.iconDrop(m: CellMetrics, layout: Layout): Double =
    if (layout == Layout.BASELINE && m.labelLines < 2) baselineIconDrop else 0.0

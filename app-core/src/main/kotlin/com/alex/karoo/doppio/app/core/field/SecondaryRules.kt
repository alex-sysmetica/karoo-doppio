package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.math.JsMath

/**
 * What a step of Secondary size means in px, and where the second value starts after its icon.
 * A cell gives two sizes to count from: `s0`, where the second value's digits are as tall as the
 * name's capitals, and `sMax`, half the native main. Both are in px of the value face.
 *
 * The engine reads [FieldStyle.secondaryRules]: [CURRENT] is the rider's. A test may give
 * others, such as the rules the recorded fixtures were made with.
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
     * whatever its first digit, so the second value never moves as the main ticks.
     */
    fun baselineGap(main: Int, tokens: FieldTokens): Double

    /** Header: the clear px from the second value's icon box to its text. */
    fun iconGap(tokens: FieldTokens): Int

    /**
     * Header: whether a mark's ink keeps the clears from the card's top and between the icon
     * rows as the shape's does, so a mark moves its icon. Off, the rider's rule: icons are placed
     * by their shapes ([IconInk.shapeOf]), and a mark only stays in the card and off the other
     * row's ink.
     */
    val marksKeepClears: Boolean

    /**
     * Header, the second value below the name: the least px its icon sits below the place its
     * row gives it, beside text, and in a zone chip placed on its row ([chipIconOnRow]); the
     * same in every cell. More where the rows need more room.
     */
    val secondIconDrop: Double

    /**
     * Header, the second value below the name: whether the main icons stay centred on the name
     * where the icon rows come too close, the second row alone moving down. Off, the mock's rule:
     * the rows move apart half each, the main icons up.
     */
    val mainIconsStay: Boolean

    /**
     * Header: whether a mark's ink moves the icon rows apart where it would reach the other
     * row's ink. Off, only the shapes keep their clear between the rows; a mark stays in the
     * card.
     */
    val marksMoveRows: Boolean

    /**
     * Header: whether a zone chip's icon is placed as an icon beside text is, on its row with
     * [secondIconDrop], rather than centred on the chip.
     */
    val chipIconOnRow: Boolean

    /**
     * Header, Main size Per field: whether a field's main takes the smaller of the sizes it gets
     * with its second value below and above the name, in the same cell, so that one value shows
     * at one main size in every Header preset. Off, the mock's rule: below the name the main
     * grows into the room beside the second value.
     */
    val oneMainSize: Boolean

    /**
     * Header: whether one value in one cell looks alike in every Header preset, under both Main
     * sizes. The second value takes the larger step down of both lines and the main, at that step,
     * the smaller size; the field's own line is fitted at both, so below the name the second value
     * sits evenly between the name and that main, as the name does above it. Same for all takes
     * the smaller size of both lines. Off, each line fits alone ([oneMainSize] may share the main).
     */
    val linesAlike: Boolean

    companion object {
        /** The rider's rules, −3 … 3 ([SecondarySize]). */
        val CURRENT: SecondaryRules = Current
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
     * The second value starts after its icon as the name does after the icons.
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
         * Owner, 2026-12-09 (KE-105): the mock's room (a fifth of the main, 12 px at least) read
         * too wide beside LAP TIME and SPEED: 15 % of the main, 10 px at least.
         */
        override fun baselineGap(main: Int, tokens: FieldTokens): Double =
            maxOf(GAP_MIN, GAP_RATIO * main)

        private const val GAP_MIN = 10.0
        private const val GAP_RATIO = 0.15

        override val marksKeepClears: Boolean = false

        /**
         * Owner, 2026-12-07: "three points as the default minimum", as "a global rule" for
         * every cell.
         */
        override val secondIconDrop: Double = 3.0

        /** Owner, 2026-12-07: the main icon is always centred on the name. */
        override val mainIconsStay: Boolean = true

        /**
         * Owner, 2026-12-07, a trial: LAP AVG SPEED / AVG SPEED's second icon where SPEED / AVG
         * SPEED has it.
         */
        override val marksMoveRows: Boolean = false

        /** Owner, 2026-12-07: HR ZONE's icon sat above the other second icons. */
        override val chipIconOnRow: Boolean = true

        /**
         * Owner, 2026-12-09 (KE-105): Header and Header, second in colour drew a larger main
         * than Header, above the name; one size for all three, more room under the second value.
         */
        override val oneMainSize: Boolean = true

        /**
         * Owner, 2026-12-09 (KE-105): above or below the name changes neither the main's size nor
         * the second value's; only Secondary size does. Below the name the gap as above it.
         */
        override val linesAlike: Boolean = true
    }
}

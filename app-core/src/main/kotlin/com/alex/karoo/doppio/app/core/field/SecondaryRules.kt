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

    /** Header: the clear px from the second value's icon box to its text. */
    fun iconGap(tokens: FieldTokens): Int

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
    }
}

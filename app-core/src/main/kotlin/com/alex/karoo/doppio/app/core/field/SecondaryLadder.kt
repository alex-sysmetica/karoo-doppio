package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.math.JsMath

/**
 * What a step of Secondary size means in px: the second value's size, and the main's share of
 * its native size that makes room for it. A cell gives two sizes to count from: [second]'s `s0`,
 * where the second value's digits are as tall as the name's capitals, and `sMax`, half the
 * native main. Both are in px of the value face.
 *
 * The engine reads [FieldStyle.ladder]: [STEPS] is the rider's. A test may give another, such as
 * the six sizes the recorded fixtures were made with.
 */
interface SecondaryLadder {
    /** The second value's size in px at [step]. */
    fun second(step: Int, s0: Int, sMax: Int): Int

    /** The main's share of its native size at [step], in Header. */
    fun mainShare(step: Int): Double

    /** The smallest share of any step: the least a main gives up for a second value's chip. */
    val leastShare: Double

    /** Baseline: the second value's share of the main at [step], in a cell of native main [n]. */
    fun baselineShare(step: Int, s0: Int, sMax: Int, n: Int): Double

    companion object {
        /** The rider's ladder, −3 … 3 ([SecondarySize]). */
        val STEPS: SecondaryLadder = Steps
    }

    /**
     * Each plus step takes the second value a third of the way from `s0` to `sMax`, and the main
     * a tenth of its size down; each minus step takes a tenth off `s0` and leaves the main whole.
     * Baseline sets the second value at the same share of the main as Header's: at 0 it is as
     * tall as the name's capitals, at 3 half the main.
     */
    private object Steps : SecondaryLadder {
        /** Indexed by the step's distance from 0. */
        private val MAIN = listOf(1.0, 0.9, 0.8, 0.7)
        private val SMALLER = listOf(1.0, 0.9, 0.8, 0.7)
        private const val THIRDS = 3.0

        override fun second(step: Int, s0: Int, sMax: Int): Int = when {
            step < 0 -> JsMath.round(s0 * SMALLER[-step])
            else -> JsMath.round(s0 + ((sMax - s0) * step) / THIRDS)
        }

        override fun mainShare(step: Int): Double = MAIN[step.coerceAtLeast(0)]

        override val leastShare: Double = MAIN.last()

        override fun baselineShare(step: Int, s0: Int, sMax: Int, n: Int): Double =
            second(step, s0, sMax).toDouble() / n
    }
}

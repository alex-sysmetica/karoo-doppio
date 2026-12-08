package com.alex.karoo.doppio.ui.motion

import kotlin.math.abs

/**
 * A timing curve as CSS writes it, `cubic-bezier(x1, y1, x2, y2)`, from (0, 0) to (1, 1): [at]
 * maps the share of the time gone to the share of the way gone. With both y in 0..1 the way never
 * leaves 0..1, so a motion on it neither overshoots nor bounces back.
 */
class Ease(val x1: Double, val y1: Double, val x2: Double, val y2: Double) {
    init {
        require(x1 in 0.0..1.0 && x2 in 0.0..1.0) { "x1 and x2 must be in 0..1" }
    }

    /** The share of the way gone once [time] (0..1) of the time has; clamped outside 0..1. */
    fun at(time: Double): Double = when {
        time <= 0.0 -> 0.0
        time >= 1.0 -> 1.0
        else -> curve(solve(time), y1, y2)
    }

    /** The curve's parameter where its x is [x]: Newton's steps, then halving if they stray. */
    private fun solve(x: Double): Double {
        var t = x
        for (i in 0 until NEWTON_STEPS) {
            val off = curve(t, x1, x2) - x
            if (abs(off) < EPSILON) return t
            val slope = slope(t, x1, x2)
            if (abs(slope) < FLAT) break
            t -= off / slope
        }
        if (t in 0.0..1.0 && abs(curve(t, x1, x2) - x) < EPSILON) return t
        var low = 0.0
        var high = 1.0
        t = x
        while (high - low > EPSILON) {
            if (curve(t, x1, x2) < x) low = t else high = t
            t = (low + high) / 2
        }
        return t
    }

    private fun curve(t: Double, a: Double, b: Double): Double {
        val u = 1 - t
        return 3 * u * u * t * a + 3 * u * t * t * b + t * t * t
    }

    private fun slope(t: Double, a: Double, b: Double): Double {
        val u = 1 - t
        return 3 * u * u * a + 6 * u * t * (b - a) + 3 * t * t * (1 - b)
    }

    override fun toString(): String = "cubic-bezier($x1, $y1, $x2, $y2)"

    private companion object {
        const val NEWTON_STEPS = 8
        const val EPSILON = 1e-6
        const val FLAT = 1e-6
    }
}

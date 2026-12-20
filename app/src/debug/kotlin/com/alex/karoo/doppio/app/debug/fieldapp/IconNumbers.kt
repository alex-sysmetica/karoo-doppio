package com.alex.karoo.doppio.app.debug.fieldapp

import java.math.BigDecimal
import java.math.RoundingMode

/** How the Icons page writes its numbers: every number of the page goes through [fmt]. */
object IconNumbers {
    /** The minus sign the page writes (U+2212), not a hyphen. */
    const val MINUS = '\u2212'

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
}

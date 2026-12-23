package com.alex.karoo.doppio.ui.engine

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The chip strip's scroll, in whole px: the one rule for the keys, which move the focus from chip
 * to chip ([Page]), and for a pick, which moves the chips themselves (`chipPicker`).
 */
internal object ChipStrip {
    /** The largest scroll of a strip whose last chip ends at [end]: that chip is whole. */
    fun maxScroll(end: Double): Int = max(0, (end - EngineDims.STRIP_RIGHT).roundToInt())

    /**
     * The scroll nearest to [scroll] at which a chip at [x] in the strip, [w] wide, is whole
     * between [EngineDims.STRIP_LEFT] and [EngineDims.STRIP_RIGHT] (rule 14). Not clamped to the
     * strip's length.
     */
    fun keepWhole(x: Int, w: Double, scroll: Int): Int {
        var to = scroll.toDouble()
        if (x - to < EngineDims.STRIP_LEFT) to = (x - EngineDims.STRIP_LEFT).toDouble()
        if (x + w - to > EngineDims.STRIP_RIGHT) to = x + w - EngineDims.STRIP_RIGHT
        return to.roundToInt()
    }
}

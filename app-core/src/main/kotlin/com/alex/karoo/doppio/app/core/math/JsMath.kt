package com.alex.karoo.doppio.app.core.math

import kotlin.math.ceil as ceilOf
import kotlin.math.floor as floorOf

/**
 * Numbers as JavaScript rounds and prints them. The field's layout rules were worked out in
 * JavaScript, and a size that rounds another way is another picture. So the layout code rounds
 * here and nowhere else. Every result fits an [Int]: these are px of a small screen.
 */
object JsMath {
    /** A half goes up, also below zero: `round(2.5)` is 3, `round(-2.5)` is -2. */
    fun round(x: Double): Int = floorOf(x + 0.5).toInt()

    /** The whole number at or below [x]. `floor(180 * 0.70)` is 125: that product is under 126. */
    fun floor(x: Double): Int = floorOf(x).toInt()

    /** The whole number at or above [x]. */
    fun ceil(x: Double): Int = ceilOf(x).toInt()

    /**
     * The text of a decimal text rounded to a whole number: "99.5" gives "100", "-0.4" gives "0"
     * (JavaScript prints minus zero without its sign).
     */
    fun roundText(value: String): String = floorOf(value.toDouble() + 0.5).toLong().toString()
}

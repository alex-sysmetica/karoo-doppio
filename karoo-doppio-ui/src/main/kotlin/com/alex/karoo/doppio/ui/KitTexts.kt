// STUB: owned by P2
package com.alex.karoo.doppio.ui

/**
 * The few words the kit itself needs, in the app's language. The kit holds no string table:
 * every other text arrives finished in an element.
 */
interface KitTexts {
    /** The action pill's word for [word]. */
    fun pill(word: PillWord): String

    /** The back pill's word. */
    val back: String

    /** The back pill's spoken label. */
    val backSpoken: String

    /** The toggle's word while on. */
    val on: String

    /** The toggle's word while off. */
    val off: String
}

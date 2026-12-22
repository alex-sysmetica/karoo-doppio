package com.alex.karoo.doppio.app.core.field.layout

/**
 * The numbers of Header's layout, the second value on its own header line. What a Secondary size
 * gives, and the gap after the second value's icon, are the style's (`SecondaryRules`).
 */
internal object HeaderRules {
    /**
     * A full-width cell has no second name line: its second header line sits this many label
     * sizes under the first.
     */
    const val FULL_PITCH: Double = 30.0 / 33

    /** Where the main makes room for the header, it stays at least this many second sizes. */
    const val FULL_FLOOR: Double = 1.25

    /** The clear rows between a glyph that reaches below the second value's line and the main. */
    const val SLASH_CLEAR: Int = 3

    /** The digit the main's first ink row is measured on, in a half-width cell. */
    const val MAIN_TOP_REF: Char = '5'

    /** The same at full width, and in a half-width cell where the main makes room. */
    const val MAIN_TOP_REF_ROOM: Char = '8'

    /** The digit the second value's first ink row is measured on. */
    const val SEC_TOP_REF: Char = '0'

    /** The digit its last ink row is measured on, without the glyphs that reach below it. */
    const val SEC_BOTTOM_REF: Char = '8'

    /** The same with the second value's line above the name. */
    const val ABOVE_BOTTOM_REF: Char = '3'
}

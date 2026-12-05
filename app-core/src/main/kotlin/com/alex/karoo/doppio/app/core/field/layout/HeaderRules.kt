package com.alex.karoo.doppio.app.core.field.layout

/**
 * The numbers of Header's layout, the second value on its own header line. Written as literals:
 * `floor(180 × 0.70)` gives 125.
 */
internal object HeaderRules {
    /**
     * The main's share of its native size per Secondary size: size 1 takes the first, size 6 the
     * last. The second value grows over the same six sizes from the header's capitals to half the
     * native main.
     */
    val C_MAIN: List<Double> = listOf(1.0, 0.94, 0.88, 0.82, 0.76, 0.70)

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

    /**
     * With the line above the name, the name keeps its distance from how far the live second
     * text reaches below its line, so it can move 1 px as the text changes. The layout does so;
     * `StabilityTest` lets the name lines and the icons move with it.
     */
    const val ABOVE_BOTTOM_ON_LIVE_TEXT: Boolean = true

    /**
     * The second value is placed by the ink of its live text, so it can move 1 px sideways as the
     * text changes. The layout does so; `StabilityTest` lets the second value's glyphs move
     * sideways with it, never up or down.
     */
    const val SECONDARY_INK_ON_LIVE_TEXT: Boolean = true
}

package com.alex.karoo.doppio.app.core.field.layout

/** The rules for words that the layout code decides by itself. */
internal object NameRules {
    /**
     * The chip word of the zone pair that Main size Same for all probes with: one word in every
     * language, so the main size of a cell does not change with the language.
     */
    const val SAME_PROBE_ZONE_WORD = "ZONE"

    /**
     * Long names on two lines: a Japanese or Chinese name without a space breaks in the middle,
     * where a name in words breaks between them.
     */
    const val CJK_WRAP_MID = true

    /**
     * The least clear px between the icon boxes and the name beside them, one number for every
     * language and both styles (KE-171). A mark, as a lap badge or an arrow, reaches the edge of
     * its icon's box, so a name closer than this nearly touches it.
     *
     * It decides only the size: a name that comes closer keeps its text and its lines and gets
     * smaller text. Which form of a name is drawn, and where it breaks, go by [NameLayout.room],
     * which starts at the label's smaller icon gap. Header counts its gaps from the name as drawn,
     * so its values may follow a smaller name by a px. A name that should stay at full size gets
     * a shorter text in its table of names, never a rule here.
     */
    const val MIN_ICON_SPACE = 12.0
}

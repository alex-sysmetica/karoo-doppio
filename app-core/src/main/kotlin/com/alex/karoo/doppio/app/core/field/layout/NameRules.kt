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
}

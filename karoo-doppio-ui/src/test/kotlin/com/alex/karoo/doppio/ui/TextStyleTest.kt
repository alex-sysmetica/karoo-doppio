package com.alex.karoo.doppio.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** The text styles keep the weights and sizes of the Karoo's own text. */
class TextStyleTest {
    /**
     * Plex Sans is drawn Medium or SemiBold, as the Karoo draws it. Only the segmented word is
     * measured Bold, as a picked option draws it, so that a pick never moves the others.
     */
    @Test
    fun plainTextIsMediumAndEmphasisSemiBold() {
        val sans = TextStyle.entries.filter { it.family == TextFamily.SANS } - TextStyle.SEGMENT
        assertEquals(setOf(500, 600), sans.map { it.weight }.toSet())
        listOf(TextStyle.BODY, TextStyle.SMALL, TextStyle.SUB, TextStyle.LEAD, TextStyle.TITLE)
            .forEach { assertEquals(it.name, 500, it.weight) }
        assertEquals(700, TextStyle.SEGMENT.weight)
    }

    /** A setting's name above its control is the Karoo's setting heading: 18 sp, Medium. */
    @Test
    fun aSettingsNameIsTheKaroosSettingHeading() {
        assertEquals(34.0, TextStyle.LABEL.sizePx, 0.0)
        assertEquals(500, TextStyle.LABEL.weight)
    }

    /**
     * Intros, notes and footers are the Karoo's page intro, and the eyebrow its caps labels: 12 sp,
     * drawn at 23 px. Captions are its smallest text, 11 sp: 21 px.
     */
    @Test
    fun smallTextIsTheKaroosPageIntroAndCaptionsItsSmallest() {
        assertEquals(23.0, TextStyle.SMALL.sizePx, 0.0)
        assertEquals(23.0, TextStyle.EYEBROW.sizePx, 0.0)
        assertEquals(21.0, TextStyle.CAPTION.sizePx, 0.0)
    }
}

package com.alex.karoo.doppio.app.field

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** The one line of the font report. */
class FontReportTest {
    private val faces = linkedMapOf("VALUE" to "relative", "MONO" to "plex_mono_medium")

    @Test
    fun theLineNamesEachFaceAndTheDelta() {
        assertEquals(
            "standIn=false VALUE=[relative] MONO=[plex_mono_medium] delta=-1.26px",
            FontReport(standIn = false, faces = faces, advanceDelta = -1.2562).line(),
        )
    }

    @Test
    fun withoutTheSystemFamilyThereIsNoDelta() {
        assertEquals(
            "standIn=true delta=none",
            FontReport(standIn = true, faces = emptyMap(), advanceDelta = Double.NaN).line(),
        )
    }

    @Test
    fun theLineIsOneLine() {
        assertFalse(FontReport(true, faces, 0.0).line().contains('\n'))
    }
}

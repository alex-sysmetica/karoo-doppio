package com.alex.karoo.doppio.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When the app's own pages are in night colours (KE-176). */
class NightRuleTest {
    /** A dark ride field opens a dark page, without a visit to Settings first. */
    @Test
    fun aNewRidersPagesGoWithTheKaroo() {
        assertEquals(NightMode.KAROO, AppSettings().nightMode)
        assertFalse(NightRule.night(AppSettings(), karoo = false))
        assertTrue(NightRule.night(AppSettings(), karoo = true))
    }

    @Test
    fun onAndOffAreTheRidersWordWhateverTheKarooDoes() {
        for (karoo in listOf(false, true)) {
            assertTrue(NightRule.night(AppSettings(nightMode = NightMode.ON), karoo))
            assertFalse(NightRule.night(AppSettings(nightMode = NightMode.OFF), karoo))
        }
    }
}

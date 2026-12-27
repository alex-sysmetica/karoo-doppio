package com.alex.karoo.doppio.app.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one rule for the night colours of the app's pages. */
class NightRuleTest {
    @Test
    fun aNewRiderHasDayPages() = assertFalse(NightRule.night(AppSettings()))

    @Test
    fun nightModeTurnsThePagesDark() =
        assertTrue(NightRule.night(AppSettings(nightMode = NightMode.ON)))
}

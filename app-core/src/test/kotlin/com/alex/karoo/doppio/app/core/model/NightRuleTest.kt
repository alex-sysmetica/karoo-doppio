package com.alex.karoo.doppio.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When the app's own pages are in night colours (KE-176). */
class NightRuleTest {
    /** A dark ride field opens a dark page, and without a ride the evening decides. */
    @Test
    fun aNewRidersPagesGoWithTheRidePagesAndElseWithTheSun() {
        val app = AppSettings()
        assertEquals(NightMode.AUTO, app.nightMode)
        assertEquals(NightIdle.SUNSET, app.nightIdle)
        for (now in moments) {
            val expected = if (now.riding) now.karoo else now.sunDown
            assertEquals("$now", expected, NightRule.night(app, now))
        }
    }

    @Test
    fun withoutARideAutomaticDoesWhatItsStripSays() {
        val light = AppSettings(nightIdle = NightIdle.LIGHT)
        val dark = AppSettings(nightIdle = NightIdle.DARK)
        for (now in moments) {
            assertEquals("$now", now.riding && now.karoo, NightRule.night(light, now))
            assertEquals("$now", !now.riding || now.karoo, NightRule.night(dark, now))
        }
    }

    /** The two others say the same in a ride, whatever the strip of Automatic holds. */
    @Test
    fun theOtherWaysAreTheRidersWordInARideToo() {
        for (idle in NightIdle.entries) for (now in moments) {
            fun night(mode: NightMode) =
                NightRule.night(AppSettings(nightMode = mode, nightIdle = idle), now)
            assertFalse("$now", night(NightMode.LIGHT))
            assertTrue("$now", night(NightMode.DARK))
        }
    }

    /** Doppio asks where the Karoo is for no other way than After sunset. */
    @Test
    fun onlyAWayWithASunsetHangsOnTheSun() {
        for (mode in NightMode.entries) for (idle in NightIdle.entries) {
            val app = AppSettings(nightMode = mode, nightIdle = idle)
            val turns = moments.any {
                NightRule.night(app, it) != NightRule.night(app, it.copy(sunDown = !it.sunDown))
            }
            assertEquals("$mode $idle", turns, NightRule.bySun(app))
            val same = moments.map { NightRule.night(app, it) }.toSet().size == 1
            assertEquals("$mode $idle", same, NightRule.fixed(app))
        }
    }

    private val moments = listOf(false, true).flatMap { riding ->
        listOf(false, true).flatMap { karoo ->
            listOf(false, true).map { NightNow(riding, karoo, sunDown = it) }
        }
    }
}

package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.R
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.NightIdle
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.model.NightNow
import org.junit.Assert.assertEquals
import org.junit.Test

/** The window the system draws while Doppio starts (KE-176). */
class NightWindowTest {
    private fun theme(app: AppSettings, now: NightNow = NightNow()) =
        NightWindow.startingTheme(app, now)

    @Test
    fun aFixedLookIsTheWindowsToo() {
        for (now in listOf(NightNow(), NightNow(riding = true, karoo = true, sunDown = true))) {
            assertEquals(PLAIN, theme(AppSettings(nightMode = NightMode.LIGHT), now))
            val dark = theme(AppSettings(nightMode = NightMode.DARK), now)
            assertEquals(R.style.Theme_Doppio_Night, dark)
        }
    }

    /** As long as both turn together, the system takes the look of the start itself. */
    @Test
    fun automaticTurnsWithTheKarooWhileTheyLookAlike() {
        for (now in listOf(NightNow(), NightNow(karoo = true, sunDown = true))) {
            assertEquals(R.style.Theme_Doppio_Karoo, theme(AppSettings(), now))
        }
    }

    /** A Karoo that is always light or always dark says nothing about Doppio without a ride. */
    @Test
    fun automaticKeepsItsOwnLookWhereTheKaroosIsAnother() {
        assertEquals(R.style.Theme_Doppio_Night, theme(AppSettings(), NightNow(sunDown = true)))
        assertEquals(PLAIN, theme(AppSettings(), NightNow(karoo = true)))
    }

    /** Without a ride a strip on Always light or Always dark never turns, whatever the Karoo does. */
    @Test
    fun aFixedLookWithoutARideIsTheWindowsTooWhileThereIsNone() {
        val dark = AppSettings(nightIdle = NightIdle.DARK)
        assertEquals(R.style.Theme_Doppio_Night, theme(dark, NightNow(karoo = true)))
        assertEquals(R.style.Theme_Doppio_Night, theme(dark))
        val light = AppSettings(nightIdle = NightIdle.LIGHT)
        assertEquals(PLAIN, theme(light))
        assertEquals(PLAIN, theme(light, NightNow(karoo = true)))
        val ride = NightNow(riding = true, karoo = true)
        assertEquals(R.style.Theme_Doppio_Karoo, theme(light, ride))
    }

    private companion object {
        /** `Resources.ID_NULL`: the manifest's own theme. */
        const val PLAIN = 0
    }
}

package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a cold start opens by the two switches Show each time of Settings › Developer (KE-161). */
class FirstRunPartTest {
    private val setUp = AppState(introDone = true)
    private val both = AppSettings(tourEachTime = true, setupEachTime = true)

    private fun opens(app: AppSettings, state: AppState = setUp): ScreenId? =
        ShellController.part(app, state)?.stack?.single()?.let { (it.route as Route).screen }

    @Test
    fun noSwitchOpensNoPart() {
        assertNull(opens(AppSettings()))
    }

    @Test
    fun eachSwitchOpensItsPartAlone() {
        assertEquals(ScreenId.WELCOME, opens(AppSettings(tourEachTime = true)))
        assertEquals(ScreenId.LANG, opens(AppSettings(setupEachTime = true)))
    }

    /** Both on: no part, the first run begins again. One switch alone keeps the rider set up. */
    @Test
    fun bothSwitchesBeginTheFirstRunAgain() {
        assertNull(opens(both))
        assertTrue(ShellController.firstRunAgain(both))
        assertFalse(ShellController.firstRunAgain(AppSettings()))
        assertFalse(ShellController.firstRunAgain(AppSettings(tourEachTime = true)))
        assertFalse(ShellController.firstRunAgain(AppSettings(setupEachTime = true)))
    }

    /** The first run that is not done opens whole, at Welcome, whatever the switches say. */
    @Test
    fun theFirstRunItselfIsNoPart() {
        for (app in listOf(both, AppSettings(setupEachTime = true))) {
            assertNull(opens(app, AppState()))
        }
    }
}

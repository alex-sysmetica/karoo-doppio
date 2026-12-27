package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a page wears: its colour, day or night (KE-176). */
class LookTest {
    @Test
    fun aNewRidersPagesAreInDayColoursWithThePlainPictures() {
        val look = look(AppSettings())
        assertEquals(false, look.night)
        assertNull(look.pictures)
    }

    /** The Karoo's ride pages are dark, so the pages are, until the rider says otherwise. */
    @Test
    fun theKaroosNightIsThePagesToo() {
        assertEquals("night", look(AppSettings(), karooNight = true).pictures)
        val off = AppSettings(nightMode = NightMode.OFF)
        assertNull(look(off, karooNight = true).pictures)
    }

    /**
     * The Karoo went dark while a page was on screen or the app away: no store changed, and the
     * page is built again all the same.
     */
    @Test
    fun aPageFromBeforeDuskIsStaleAfterIt() {
        val guard = ShownGuard<ShellController.Read>()
        guard.lastRead = read(AppSettings(), karooNight = false)
        guard.showing(Any(), shown = null)
        assertFalse(guard.stale { read(AppSettings(), karooNight = false) })
        assertTrue(guard.stale { read(AppSettings(), karooNight = true) })
    }

    @Test
    fun atNightThePicturesAreTheNightsOwn() = assertEquals("night", look(night).pictures)

    /** The introduction keeps Doppio's own colour until the rider picks one, at night too. */
    @Test
    fun theNightChangesNoColour() {
        assertEquals(ColourIds.DOPPIO, look(night, ScreenId.WELCOME).colour)
        assertEquals(StyleSettings().colour, look(night).colour)
    }

    private val night = AppSettings(nightMode = NightMode.ON)

    private fun look(
        app: AppSettings,
        screen: ScreenId = ScreenId.HOME,
        karooNight: Boolean = false,
    ) = ShellController.look(screen, read(app, karooNight))

    private fun read(app: AppSettings, karooNight: Boolean) = ShellController.Read(
        UiState(List(10) { FieldConfig() }, StyleSettings(), app, AppState()),
        tag = "en-US",
        zone = "Europe/Berlin",
        karooNight = karooNight,
    )
}

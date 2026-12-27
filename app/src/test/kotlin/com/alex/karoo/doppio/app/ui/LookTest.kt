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
import org.junit.Assert.assertNull
import org.junit.Test

/** What a page wears: its colour, day or night (KE-176). */
class LookTest {
    @Test
    fun aNewRidersPagesAreInDayColoursWithThePlainPictures() {
        val look = look(AppSettings())
        assertEquals(false, look.night)
        assertNull(look.pictures)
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

    private fun look(app: AppSettings, screen: ScreenId = ScreenId.HOME) =
        ShellController.look(
            screen,
            UiState(List(10) { FieldConfig() }, StyleSettings(), app, AppState()),
        )
}

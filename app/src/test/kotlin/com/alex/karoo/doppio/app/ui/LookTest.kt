package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.model.NightNow
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.Route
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

    /** In a ride the pages are as the Karoo's ride pages, until the rider says otherwise. */
    @Test
    fun inARideTheKaroosNightIsThePagesToo() {
        assertEquals("night", look(AppSettings(), now = DARK_RIDE).pictures)
        val light = AppSettings(nightMode = NightMode.LIGHT)
        assertNull(look(light, now = DARK_RIDE).pictures)
    }

    /**
     * The sun went down while a page was on screen or the app away: no store changed, and the
     * page is built again all the same.
     */
    @Test
    fun aPageFromBeforeDuskIsStaleAfterIt() {
        val guard = ShownGuard<ShellController.Read>()
        guard.lastRead = read(AppSettings(), NightNow())
        guard.showing(Any(), shown = null)
        assertFalse(guard.stale { read(AppSettings(), NightNow()) })
        assertTrue(guard.stale { read(AppSettings(), NightNow(sunDown = true)) })
    }

    @Test
    fun atNightThePicturesAreTheNightsOwn() = assertEquals("night", look(night).pictures)

    /** The introduction keeps Doppio's own colour until the rider picks one, at night too. */
    @Test
    fun theNightChangesNoColour() {
        assertEquals(ColourIds.DOPPIO, look(night, ScreenId.WELCOME).colour)
        assertEquals(StyleSettings().colour, look(night).colour)
    }

    /**
     * Every page about a field with a colour of its own wears that colour, so its ✓ is as the
     * examples beside it (KE-221): a Blend's, a specialty field's and those of one card. A field
     * whose own style has no colour, and every other page, wears the app's.
     */
    @Test
    fun thePagesOfAFieldWearItsOwnColour() {
        val cherry = StylePatch(colour = ColourIds.CHERRY)
        val plain = StylePatch(lapAvgBar = false)
        val shared = StyleSettings().copy(colour = ColourIds.COBALT)
        val ui = UiState(
            listOf(FieldConfig(style = cherry), FieldConfig(style = plain), FieldConfig()),
            shared, AppSettings(), AppState(),
            specials = listOf(SpecialConfig(style = cherry), SpecialConfig()),
        )
        fun colour(route: Route) = ShellController.look(route, read(ui, NightNow())).colour
        val blend = listOf(
            ScreenId.FIELD, ScreenId.STYLE, ScreenId.PRESETS, ScreenId.COLOUR, ScreenId.BLENDS,
            ScreenId.PICK_VALUE, ScreenId.ON_TAP, ScreenId.TRIM,
        )
        for (screen in blend) {
            val seen = (1..3).map { colour(Route(screen, slot = Slot(it))) }
            assertEquals(screen.id, listOf(ColourIds.CHERRY, shared.colour, shared.colour), seen)
        }
        for (screen in listOf(ScreenId.SPECIAL, ScreenId.HOUSE_TRIOS, ScreenId.STYLE)) {
            val seen = (1..2).map { colour(Route(screen, special = SpecialSlot(it))) }
            assertEquals(screen.id, listOf(ColourIds.CHERRY, shared.colour), seen)
        }
        val card = Route(ScreenId.SPECIAL_CARD, special = SpecialSlot(1), card = 2)
        assertEquals(ColourIds.CHERRY, colour(card))
        val others = listOf(ScreenId.HOME, ScreenId.FIELDS, ScreenId.SPECIALS, ScreenId.STYLE)
        for (screen in others) assertEquals(screen.id, shared.colour, colour(Route(screen)))
    }

    private val night = AppSettings(nightMode = NightMode.DARK)

    private fun look(
        app: AppSettings,
        screen: ScreenId = ScreenId.HOME,
        now: NightNow = NightNow(),
    ) = ShellController.look(Route(screen), read(app, now))

    private fun read(app: AppSettings, now: NightNow) =
        read(UiState(List(10) { FieldConfig() }, StyleSettings(), app, AppState()), now)

    private fun read(ui: UiState, now: NightNow) = ShellController.Read(
        ui,
        tag = "en-US",
        zone = "Europe/Berlin",
        night = now,
    )

    private companion object {
        val DARK_RIDE = NightNow(riding = true, karoo = true)
    }
}

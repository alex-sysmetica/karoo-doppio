package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.PageLink
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.ShellState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * What the launcher's icon opens while Doppio runs (KE-163): Home over a page that a card or a
 * ride field's tap opened, and nothing over any other, so the rider stays where they are.
 */
class IconStartTest {
    private val setUp =
        AppState(introDone = true, voiceAsked = true, updateSeen = UpdatePages.VERSION)
    private val voices = StringTables.voices(Lang("en"))

    private fun stack(vararg routes: Route) = ShellState(routes.map { Entry(it) })

    private fun opens(shown: ShellState, state: AppState = setUp): List<ScreenId>? =
        ShellController.fromIcon(shown, state, voices)?.stack?.map { (it.route as Route).screen }

    /** The page alone, as the link opened it, and pages the rider went on to from it. */
    @Test
    fun overAPageOfACardOrATapItOpensHome() {
        for (link in PageLink.entries) {
            val page = Route(link.screen, slot = Slot(3))
            assertEquals("$link", listOf(ScreenId.HOME), opens(stack(page)))
            val on = stack(page, Route(ScreenId.PICK_VALUE, Slot(3), PickRole.MAIN))
            assertEquals("$link", listOf(ScreenId.HOME), opens(on))
        }
    }

    /**
     * Clear on a specialty field's page that a tap opened leaves the list alone (KE-206). Home
     * cannot be reached from there either, and not from a place the rider opens on it.
     */
    @Test
    fun overTheListThatClearLeavesItOpensHome() {
        val list = Route(ScreenId.SPECIALS)
        val place = Route(ScreenId.SPECIAL, special = SpecialSlot(2))
        assertEquals(listOf(ScreenId.HOME), opens(stack(list)))
        assertEquals(listOf(ScreenId.HOME), opens(stack(list, place)))
        assertEquals(listOf(ScreenId.WELCOME), opens(stack(list), AppState()))
        assertNull(opens(stack(Route(ScreenId.HOME), list, place)))
    }

    /** A tap opens its page before the first run is done too: the icon then begins that run. */
    @Test
    fun beforeTheFirstRunIsDoneItOpensWelcome() {
        val blend = stack(Route(ScreenId.FIELD, slot = Slot(1)))
        assertEquals(listOf(ScreenId.WELCOME), opens(blend, AppState()))
    }

    /** The pages after an update come with the next start from the icon too (KE-214). */
    @Test
    fun aRiderWhoDidNotSeeThemYetGetsThemFirst() {
        val blend = stack(Route(ScreenId.FIELD, slot = Slot(1)))
        assertEquals(listOf(ScreenId.UPDATE_NEW), opens(blend, AppState(introDone = true)))
        assertEquals(listOf(ScreenId.VOICE_NEW), opens(blend, setUp.copy(voiceAsked = false)))
    }

    @Test
    fun aRiderOnTheirOwnWayStaysWhereTheyAre() {
        assertNull(opens(stack(Route(ScreenId.HOME))))
        val deep = stack(
            Route(ScreenId.HOME),
            Route(ScreenId.FIELDS),
            Route(ScreenId.FIELD, slot = Slot(1)),
        )
        assertNull(opens(deep))
        assertNull(opens(stack(Route(ScreenId.WELCOME), Route(ScreenId.INTRO1)), AppState()))
        // Skip drops the introduction: Language is then the bottom of the setup.
        assertNull(opens(stack(Route(ScreenId.LANG), Route(ScreenId.TINT)), AppState()))
    }
}

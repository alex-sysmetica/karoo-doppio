package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.PillWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** The kit's words over the app's texts. */
class ShellTextsTest {
    private val en = ShellTexts(StringTables.strings(Lang("en")))

    @Test
    fun eachPillWordIsItsKey() {
        val keys = mapOf(
            PillWord.OPEN to "Open", PillWord.SELECT to "Select", PillWord.FILTER to "Filter",
            PillWord.TURN_ON to "Turn on", PillWord.TURN_OFF to "Turn off",
            PillWord.SHOW_ALL to "Show all",
            PillWord.COLLAPSE to "Collapse", PillWord.EXPAND to "Expand", PillWord.CLEAR to "Clear",
            PillWord.DELETE to "Delete",
            PillWord.SETUP to "Setup", PillWord.HOME to "Home", PillWord.CHANGE to "Change",
        )
        assertEquals(PillWord.entries.toSet(), keys.keys)
        keys.forEach { (word, text) -> assertEquals(text, en.pill(word)) }
        assertEquals(StringIds.PILL_SETUP, PillWords.text(PillWord.SETUP))
    }

    @Test
    fun theBackPillSaysBackAndTheToggleOnOrOff() {
        assertEquals("Back", en.back)
        assertEquals("Back", en.backSpoken)
        assertEquals("On", en.on)
        assertEquals("Off", en.off)
    }

    @Test
    fun theBuildersWordsAreTheSpokenKeys() {
        assertEquals("selected", en.selected)
        assertEquals("option 2 of 6", en.positionOption(2, 6))
        assertEquals("option 1 of 2 in Highlight", en.positionOptionIn(1, 2, "Highlight"))
        assertEquals("option 3 of 4, Speed", en.positionOptionGroup(3, 4, "Speed"))
        assertEquals("Setup, page 1 of 7", en.pageOf("Setup", 1, 7))
        assertEquals("Version 1.0.0", en.versionOf("1.0.0"))
        assertEquals("Speed, 4 blends", en.joinComma("Speed", "4 blends"))
        assertEquals("Presets. Baseline", en.joinPeriod("Presets", "Baseline"))
    }

    /** A title keeps the app's name as written; the rest goes to lower case. */
    @Test
    fun aTitleIsSpokenInSentenceCaseWithTheAppsName() {
        assertEquals("House blends", en.titleSpoken("HOUSE BLENDS"))
        assertEquals("Help build Doppio", en.titleSpoken("HELP BUILD DOPPIO"))
        val uk = ShellTexts(StringTables.strings(Lang("uk")))
        assertEquals("Долучайся до Doppio", uk.titleSpoken("ДОЛУЧАЙСЯ ДО DOPPIO"))
    }

    /** P0's harness could not see it: its stub answered "" for every word. */
    @Test
    fun theContextsWordsAreInTheAppLanguage() {
        val line = ScreenFixtures.line(Lang("de"), "settings__fresh")
        val ctx = line.ctx()
        assertEquals(ctx.t[StringIds.BACK], ctx.texts.back)
        assertNotEquals(en.back, ctx.texts.back)
        assertEquals(ctx.t[StringIds.SELECT], ctx.texts.pill(PillWord.SELECT))
    }
}

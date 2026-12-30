package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenLine
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The first-run pages on the recorded widths, in English, and the last one in every language:
 * each but the language list fits one screen, its content above the bottom pills. The faint
 * version stays between the pills.
 */
class FirstRunFitTest {
    @Test
    fun theFirstRunPagesFitOneScreen() = eachLine(ALL - SCROLLING) { line, frame ->
        assertTrue("${line.where}: ends at ${frame.bottom()}", frame.bottom() <= Dims.BOTTOM)
        assertEquals(line.where, Dims.SCREEN_H, frame.contentHeight)
    }

    /** All set ends with where to find the setup again: no blur over that line (KE-205). */
    @Test
    fun theLastPageFitsInEveryLanguage() = ScreenFixtures.langs.forEach { lang ->
        eachLine(setOf(ScreenId.DONE), lang) { line, frame ->
            assertEquals(line.where, Dims.SCREEN_H, frame.contentHeight)
            assertFalse(line.where, frame.blursEdges)
        }
    }

    /** On every page between the pills; where the page scrolls, over a blur (KE-205). */
    @Test
    fun theVersionStaysAndOnlyAPageThatScrollsBlursItsEdges() = eachLine(FIRST_RUN) { line, frame ->
        val version = frame.elements.single { it.id.id == VERSION }
        assertTrue(line.where, version.fixed)
        assertEquals(line.where, Dims.VER_Y.toDouble(), version.rect.y, 0.0)
        assertEquals(line.where, frame.contentHeight > Dims.SCREEN_H, frame.blursEdges)
    }

    private fun eachLine(
        screens: Set<ScreenId>,
        lang: Lang = Lang("en"),
        check: (ScreenLine, ScreenFrame<BuildCtx>) -> Unit,
    ) {
        val lines = ScreenFixtures.lines(lang).filter { it.screen in screens }
        assertTrue("no first-run line", lines.isNotEmpty())
        lines.forEach { check(it, Screens.screen(it.route).build(it.ctx())) }
    }

    /** The bottom of the content that scrolls. */
    private fun ScreenFrame<BuildCtx>.bottom(): Double =
        elements.filter { !it.fixed }.maxOf { it.rect.y + it.rect.h }

    private companion object {
        const val VERSION = "appver"

        /** The pages with the version between the pills: the others have it over their heading. */
        val FIRST_RUN = setOf(
            ScreenId.WELCOME,
            ScreenId.INTRO1,
            ScreenId.INTRO2,
            ScreenId.INTRO3,
            ScreenId.INTRO4,
            ScreenId.LANG,
            ScreenId.TINT,
            ScreenId.NIGHT,
            ScreenId.VOICE,
            ScreenId.SETUP2,
            ScreenId.SETUP1,
            ScreenId.SETUP_ZONES,
            ScreenId.DONE,
        )

        val ALL = FIRST_RUN + UpdatePages.ALL

        /**
         * The pages that scroll in English: the language step, since it lists seven languages
         * (KE-205), and the page about zones after an update, with every setting of them (KE-214).
         */
        val SCROLLING = setOf(ScreenId.LANG, ScreenId.ZONES_NEW)
    }
}

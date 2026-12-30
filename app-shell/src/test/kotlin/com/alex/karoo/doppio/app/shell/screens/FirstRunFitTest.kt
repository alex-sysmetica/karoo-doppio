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
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The first-run pages on the recorded widths, in every language, state and voice: each but the
 * language list and the zones fits one screen, its content above the pills. The faint version stays
 * between the pills.
 */
class FirstRunFitTest {
    /** No line of any of them lies under the pills or the blur, in no language (KE-237). */
    @Test
    fun theFirstRunPagesFitOneScreenInEveryLanguage() {
        val wrong = mutableSetOf<String>()
        ScreenFixtures.langs.forEach { lang ->
            eachLine(ALL - SCROLLING, lang) { line, frame ->
                if (frame.contentHeight != Dims.SCREEN_H || frame.blursEdges) {
                    wrong += "${line.where}: ${frame.contentHeight} px high"
                }
                if (frame.bottom() > Dims.BOTTOM) wrong += "${line.where}: to ${frame.bottom()}"
            }
        }
        assertEquals(emptySet<String>(), wrong)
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
         * The pages that scroll: the language step, since it lists seven languages
         * (KE-205), and the page about zones, with every setting of them, after an update (KE-214)
         * and in the setup (KE-237).
         */
        val SCROLLING = setOf(ScreenId.LANG, ScreenId.ZONES_NEW, ScreenId.SETUP_ZONES)
    }
}

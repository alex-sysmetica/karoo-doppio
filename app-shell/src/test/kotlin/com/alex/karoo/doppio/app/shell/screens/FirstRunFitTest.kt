package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.ScreenId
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
 * The first-run pages on the recorded widths, in English: each fits one screen, its content above
 * the bottom pills. The faint version stays between the
 * pills on a page that fits, and follows the content on a page that scrolls.
 */
class FirstRunFitTest {
    @Test
    fun theFirstRunPagesFitOneScreen() = eachLine(ALL - SCROLLING) { line, frame ->
        assertTrue("${line.where}: ends at ${frame.bottom()}", frame.bottom() <= Dims.BOTTOM)
        assertEquals(line.where, Dims.SCREEN_H, frame.contentHeight)
    }

    @Test
    fun theVersionFollowsTheContentOnlyOnAPageThatScrolls() = eachLine(FIRST_RUN) { line, frame ->
        val version = frame.elements.single { it.id.id == VERSION }
        if (frame.contentHeight > Dims.SCREEN_H) {
            assertFalse(line.where, version.fixed)
            assertEquals(line.where, frame.bottom() + Dims.VER_UNDER, version.rect.y, 0.0)
        } else {
            assertTrue(line.where, version.fixed)
            assertEquals(line.where, Dims.VER_Y.toDouble(), version.rect.y, 0.0)
        }
    }

    private fun eachLine(
        screens: Set<ScreenId>,
        check: (ScreenLine, ScreenFrame<BuildCtx>) -> Unit,
    ) {
        val lines = ScreenFixtures.lines(Lang("en")).filter { it.screen in screens }
        assertTrue("no first-run line", lines.isNotEmpty())
        lines.forEach { check(it, Screens.screen(it.route).build(it.ctx())) }
    }

    /** The bottom of the content that scrolls, the version left out. */
    private fun ScreenFrame<BuildCtx>.bottom(): Double = elements
        .filter { !it.fixed && it.id.id != VERSION }
        .maxOf { it.rect.y + it.rect.h }

    private companion object {
        const val VERSION = "appver"

        /** The pages with the version between the pills: two have it on top. */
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

        val ALL = FIRST_RUN + ScreenId.NIGHT_NEW + ScreenId.VOICE_NEW

        /**
         * The pages that scroll in English: none. The language step fits since its rows are one
         * line and its help runs beside the Next pill (KE-105).
         */
        val SCROLLING = emptySet<ScreenId>()
    }
}

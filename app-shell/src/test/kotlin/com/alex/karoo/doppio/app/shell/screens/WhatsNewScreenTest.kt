package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.gen.ReleasesGen
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `whatsnew`: the page equals the design in every exported state and five languages, and each
 * release is a block in the design's order, its bullets split at their line breaks.
 */
class WhatsNewScreenTest {
    @Test
    fun equalsTheDesignInEveryStateAndLanguage() {
        val lines = ScreenParity.check(ScreenId.WHATS_NEW)
        println("whatsnew: $lines fixture lines equal")
    }

    @Test
    fun eachReleaseIsABlockNewestFirstWithoutStops() {
        val frame = WhatsNewScreen.build(SettingsAndTextPages.ctx(ScreenId.WHATS_NEW))
        assertTrue(frame.stops.isEmpty())
        assertNull(frame.start)
        val releases = ReleasesGen.all
        val ids = releases.indices.flatMap { i ->
            val n = i + 1
            listOf("h-v$n", "d$n", if (n == 1) "ill" else "ill$n", "b$n")
        }
        assertEquals(listOf("bar") + ids + "back", frame.elements.map { it.id.id })
        val heading = frame.elements.single { it.id.id == "h-v1" } as Text
        assertEquals(TextStyle.H2, heading.style)
        assertEquals(listOf(releases.first().version), heading.lines)
    }

    /** The picture of the release, still, and with no tint: the design draws it so. */
    @Test
    fun thePictureIsTheReleasesOwnAndStill() {
        val frame = WhatsNewScreen.build(SettingsAndTextPages.ctx(ScreenId.WHATS_NEW))
        val picture = frame.elements.single { it.id.id == "ill" } as Picture
        assertEquals(ReleasesGen.all.first().picture.ref(), picture.picture)
        assertFalse(picture.animated)
    }

    /** One bullet key holds several lines: each is a line of the block, in order. */
    @Test
    fun theBulletsBreakAtTheirLineBreaks() {
        val t = StringTables.strings(LangIds.EN)
        val bullets = ReleasesGen.all.first().bullets.flatMap { t[it].split('\n') }
        assertTrue(bullets.size > 1)
        val frame = WhatsNewScreen.build(SettingsAndTextPages.ctx(ScreenId.WHATS_NEW))
        val text = frame.elements.single { it.id.id == "b1" } as Text
        assertEquals(TextStyle.BODY, text.style)
        assertEquals(bullets, text.lines)
    }
}

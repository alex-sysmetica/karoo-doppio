package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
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

    /**
     * Two releases: block 1 is the first of the list, block 2 the next, each with its own ids,
     * version and picture, and block 2 starts block 1's last gap under it.
     */
    @Test
    fun aSecondReleaseIsTheNextBlockWithItsOwnIds() {
        val older = ReleasesGen.all.first()
        val newer = older.copy(version = "1.1.0", picture = PictureIds.HOME)
        val frame = WhatsNewScreen.page(
            SettingsAndTextPages.ctx(ScreenId.WHATS_NEW),
            listOf(newer, older),
        )
        assertEquals(
            listOf("bar", "h-v1", "d1", "ill", "b1", "h-v2", "d2", "ill2", "b2", "back"),
            frame.elements.map { it.id.id },
        )
        val byId = frame.elements.associateBy { it.id.id }
        assertEquals(listOf("1.1.0"), (byId.getValue("h-v1") as Text).lines)
        assertEquals(listOf(older.version), (byId.getValue("h-v2") as Text).lines)
        assertEquals(newer.picture.ref(), (byId.getValue("ill") as Picture).picture)
        assertEquals(older.picture.ref(), (byId.getValue("ill2") as Picture).picture)
        val b1 = byId.getValue("b1").rect
        assertEquals(b1.y + b1.h + BLOCK_GAP, byId.getValue("h-v2").rect.y, 0.0)
        val top1 = byId.getValue("h-v1").rect.y
        val top2 = byId.getValue("h-v2").rect.y
        listOf("h-v", "d", "ill", "b").forEach { part ->
            val first = byId.getValue(if (part == "ill") "ill" else "${part}1").rect
            val second = byId.getValue("${part}2").rect
            assertEquals(part, first.h, second.h, 0.0)
            assertEquals(part, first.y - top1, second.y - top2, 0.0)
        }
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

    /**
     * A part of a bullet key wider than the column wraps inside its own line break: the key is
     * split at its breaks first, then each part by the line breaker. No line holds a break.
     */
    @Test
    fun aLongBulletPartWrapsBetweenItsBreaks() {
        val english = StringTables.strings(LangIds.EN)
        val bullets = ReleasesGen.all.first().bullets
        // 10 px a character in a 432 px column: 43 fit, so the middle part takes two lines, and
        // balanced it breaks before "to wrap": the narrowest width that keeps two lines.
        val t = SettingsAndTextPages.Override(
            english,
            bullets.first(),
            "First line\nA line of the notes long enough to wrap onto a second line\nLast line",
        )
        val frame = WhatsNewScreen.build(SettingsAndTextPages.ctx(ScreenId.WHATS_NEW, t = t))
        val text = frame.elements.single { it.id.id == "b1" } as Text
        assertEquals(
            listOf(
                "First line",
                "A line of the notes long enough",
                "to wrap onto a second line",
                "Last line",
            ) + bullets.drop(1).flatMap { english[it].split('\n') },
            text.lines,
        )
    }

    private companion object {
        /** Under a release's bullets, before the next release. */
        const val BLOCK_GAP = 16.0
    }
}

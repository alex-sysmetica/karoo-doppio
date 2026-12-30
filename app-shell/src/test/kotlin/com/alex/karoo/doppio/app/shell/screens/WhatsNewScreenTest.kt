package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.gen.ReleasesGen
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.MarkLook
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `whatsnew`: the page equals its fixture lines in every recorded state and language, and
 * each release is a block, newest first, with a tick before each thing it brought.
 */
class WhatsNewScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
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
            val items = releases[i].bullets.flatMap { EN[it].split('\n') }
            val line = listOfNotNull("line$n".takeIf { n > 1 })
            val picture = if (n == 1) "ill" else "ill$n"
            line + listOf("h-v$n", "d$n", picture) + items.indices.map { "b$n-$it" }
        }
        assertEquals(listOf("1.1.1", "1.1.0", "1.0.0"), releases.map { it.version })
        assertEquals(listOf("bar") + ids + "back", frame.elements.map { it.id.id })
        val heading = frame.elements.single { it.id.id == "h-v1" } as Text
        assertEquals(TextStyle.H2, heading.style)
        assertEquals(listOf(releases.first().version), heading.lines)
    }

    /**
     * Two releases: block 1 is the first of the list, block 2 the next, each with its own ids,
     * version and picture, and block 2 starts under a line across the column.
     */
    @Test
    fun aSecondReleaseIsTheNextBlockWithItsOwnIds() {
        val older = ReleasesGen.all.last()
        val newer = older.copy(version = "1.2.0", picture = PictureIds.HOME)
        val ctx = SettingsAndTextPages.ctx(ScreenId.WHATS_NEW)
        val frame = WhatsNewScreen.page(ctx, listOf(newer, older))
        val colour = ctx.ui.style.colour
        assertEquals(
            listOf(
                "bar", "h-v1", "d1", "ill", "b1-0", "b1-1", "b1-2",
                "line2", "h-v2", "d2", "ill2", "b2-0", "b2-1", "b2-2", "back",
            ),
            frame.elements.map { it.id.id },
        )
        val byId = frame.elements.associateBy { it.id.id }
        assertEquals(listOf("1.2.0"), (byId.getValue("h-v1") as Text).lines)
        assertEquals(listOf(older.version), (byId.getValue("h-v2") as Text).lines)
        assertEquals(newer.picture.ref(colour), (byId.getValue("ill") as Picture).picture)
        assertEquals(older.picture.ref(colour), (byId.getValue("ill2") as Picture).picture)
        val b1 = byId.getValue("b1-2").rect
        val line = byId.getValue("line2").rect
        assertEquals("under the list", b1.y + b1.h + BLOCK_GAP, line.y, 0.0)
        assertEquals("as wide as the text", Dims.COL_W.toDouble(), line.w, 0.0)
        assertEquals(line.y + line.h + UNDER_LINE, byId.getValue("h-v2").rect.y, 0.0)
        val top1 = byId.getValue("h-v1").rect.y
        val top2 = byId.getValue("h-v2").rect.y
        val parts = listOf("h-v1" to "h-v2", "d1" to "d2", "ill" to "ill2") +
            (0..2).map { "b1-$it" to "b2-$it" }
        for ((of1, of2) in parts) {
            val first = byId.getValue(of1).rect
            val second = byId.getValue(of2).rect
            assertEquals(of2, first.h, second.h, 0.0)
            assertEquals(of2, first.y - top1, second.y - top2, 0.0)
        }
    }

    /** The picture of each release, still, in the rider's colour, and as high as it was drawn. */
    @Test
    fun thePicturesAreTheReleasesOwnWholeAndStill() {
        val ctx = SettingsAndTextPages.ctx(ScreenId.WHATS_NEW)
        val pictures = WhatsNewScreen.build(ctx).elements.filterIsInstance<Picture>()
        val colour = ctx.ui.style.colour
        assertEquals(ReleasesGen.all.map { it.picture.ref(colour) }, pictures.map { it.picture })
        assertEquals(listOf(180.0, 180.0, 210.0), pictures.map { it.rect.h })
        assertTrue(pictures.none { it.animated })
    }

    /** One text can hold several things, each on a line of its own: the list has them apart. */
    @Test
    fun eachThingAReleaseBroughtHasATickAndNoBullet() {
        val frame = WhatsNewScreen.build(SettingsAndTextPages.ctx(ScreenId.WHATS_NEW))
        val items = frame.elements.filterIsInstance<MarkText>()
        assertEquals(setOf(MarkLook.LIST to MarkIds.TICK), items.map { it.look to it.mark }.toSet())
        assertTrue(items.none { item -> item.lines.any { it.startsWith("•") } })
        val spoken = items.map { requireNotNull(it.spoken).label }
        val texts = ReleasesGen.all.flatMap { it.bullets }.flatMap { EN[it].split('\n') }
        assertEquals(texts.map { it.removePrefix("• ") }, spoken)
    }

    /** The release that the pages after the update are about says there what the first one said. */
    @Test
    fun theReleaseOfTheUpdatePagesListsWhatItsFirstPageDid() {
        val release = ReleasesGen.all.single { it.version == UpdatePages.VERSION }
        assertEquals(UpdateScreen.ITEMS, release.bullets)
    }

    private companion object {
        /** Under a release's list, before the line, and under the line. */
        const val BLOCK_GAP = 24.0
        const val UNDER_LINE = 20.0
        val EN = StringTables.strings(LangIds.EN)
    }
}

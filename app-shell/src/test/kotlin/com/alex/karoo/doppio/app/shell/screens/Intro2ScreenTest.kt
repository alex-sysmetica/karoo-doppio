package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.kit.Heights
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** `intro2` against its fixture lines, the state `lap_bar_on` among them. */
class Intro2ScreenTest {
    @Test
    fun everyLineOfIntro2EqualsThePage() {
        val lines = ScreenParity.check(ScreenId.INTRO2)
        assertRecordedStates(
            ScreenId.INTRO2,
            "fresh", "arrows_on", "text_on", "header", "lap_bar_on", "intro_again",
        )
        println("intro2: $lines fixture lines equal")
    }

    /**
     * Both cards are as high as the taller one's lines need, 16 px apart, and the footer 18 px
     * under them. At 20 px a character the house blend's title takes two lines and its text three:
     * 28 + 2 × 36 + 2 + 3 × 30 = 192.
     */
    @Test
    fun theCardsAreAsHighAsTheTallerOnesLines() {
        val line = ScreenFixtures.line(Lang("en"), "intro2__fresh")
        val ctx = HomeFieldChecks.measuredByLength(line.ctx(), 20.0)
        val byId = Intro2Screen.build(ctx).elements.associateBy { it.id.id }
        val c1 = byId.getValue("c1") as FieldCard
        val c2 = byId.getValue("c2") as FieldCard
        assertEquals(listOf(2, 3), listOf(c1.title.size, c1.sub.size))
        assertEquals(192.0, Heights.tile(2, 3), 0.0)
        assertEquals(listOf(192.0, 192.0), listOf(c1.rect.h, c2.rect.h))
        assertEquals(c1.rect.y + 192 + 16, c2.rect.y, 0.0)
        assertEquals(c2.rect.y + 192 + 18, byId.getValue("foot").rect.y, 0.0)
    }

    /**
     * The house blend is what is left to climb with To top, its field the one Blends draws, said
     * with its names and line (KE-104) and without the tag's word: the card has no tag.
     */
    @Test
    fun theHouseBlendIsTheClimbBlendAsBlendsShowsIt() {
        val line = ScreenFixtures.line(Lang("en"), "intro2__fresh")
        val ctx = HomeFieldChecks.measuredByLength(line.ctx())
        val c1 = Intro2Screen.build(ctx).elements.single { it.id.id == "c1" } as FieldCard
        val blend = checkNotNull(
            ctx.catalogue.blendOf(ValueIds.DOPPIO_AUTO_CLIMB_LEFT, ValueIds.DISTANCE_TO_TOP),
        )
        assertEquals(Samples.ofBlend(ctx, blend), c1.field)
        assertEquals(
            "House blend, Climb\u00A0/ descend to destination with To top. " +
                "Climb or descent left, and this climb\u2019s top",
            c1.spoken?.label,
        )
    }

    /** What no line holds: the mark and tone of Next, and the two cards without a chevron. */
    @Test
    fun nextIsAnArrowAndTheCardsHaveNoChevron() {
        val lines = ScreenFixtures.lines().filter { it.screen == ScreenId.INTRO2 }
        assertTrue("no line of intro2", lines.isNotEmpty())
        lines.forEach { line ->
            val elements = Intro2Screen.build(line.ctx()).elements.associateBy { it.id.id }
            val next = elements.getValue("next") as Pill
            assertEquals(line.where, MarkIds.NEXT, next.icon)
            assertEquals(line.where, PillTone.ACTION, next.tone)
            listOf("c1", "c2").forEach { id ->
                val card = elements.getValue(id) as FieldCard
                assertFalse("${line.where} · $id", card.chevron)
                assertFalse("${line.where} · $id", card.selected)
            }
        }
    }
}

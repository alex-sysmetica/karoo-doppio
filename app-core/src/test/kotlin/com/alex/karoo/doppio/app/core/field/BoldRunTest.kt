package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.PlacedRun
import com.alex.karoo.doppio.app.core.field.layout.RunBold
import com.alex.karoo.doppio.app.core.field.layout.ValueRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A bold value run: each glyph of the font gets an outline, and its ink grows by half of it on
 * every side, by its squeeze times that above. The advances, the rectangles and the compact
 * slash stay as they are, and without an outline every edge stays to the bit.
 */
class BoldRunTest {
    private val fake = FieldFixtures.layoutEnv(FakeMetrics)

    @Test
    fun theInkGrowsByHalfTheOutlineAndTheAdvancesStay() {
        for (step in 1..BoldStroke.MAX) for (size in listOf(29, 88, 180)) {
            val bold = RunBold.of(step, size)
            val g = bold.stroke / 2
            for (text in listOf("12.5", "88:88", "-6%")) {
                val off = run(text, size, RunBold.OFF)
                val on = run(text, size, bold)
                val at = "$text at $size px, step $step"
                assertEquals(at, off.left.toRawBits(), on.left.toRawBits())
                assertEquals(at, off.right.toRawBits(), on.right.toRawBits())
                assertEquals(at, off.inkLeft - g, on.inkLeft, EXACT)
                assertEquals(at, off.inkRight + g, on.inkRight, EXACT)
                assertEquals(at, off.top - g, on.top, EXACT)
            }
        }
    }

    @Test
    fun aSqueezedGlyphGrowsUpByItsSqueeze() {
        val size = 100
        val bold = RunBold.of(3, size)
        fun slash(bold: RunBold) = ValueRun.run(
            "/", size, Anchor.RIGHT, X, BASELINE, fake, bold,
            compact = true, font = SecondaryFont.NARROW,
        )
        val k = (slash(bold).ops(ColourRole.Secondary).single() as DrawOp.Glyph).scaleY
        assertTrue("$k", k < 1.0)
        assertEquals(slash(RunBold.OFF).top - k * bold.stroke / 2, slash(bold).top, EXACT)
        assertEquals(slash(RunBold.OFF).inkLeft - bold.stroke / 2, slash(bold).inkLeft, EXACT)
    }

    @Test
    fun eachGlyphCarriesTheOutlineAndNothingElseChanges() {
        for (font in SecondaryFont.entries) for (compact in listOf(false, true)) {
            val size = 88
            val bold = RunBold.of(2, size)
            val text = if (font == SecondaryFont.NARROW) "-6%/h" else "12.5:3"
            fun ops(bold: RunBold) = ValueRun.place(
                text, size, Anchor.RIGHT, X, BASELINE, ColourRole.Secondary, fake, bold,
                compact = compact, font = font,
            )
            val expected = ops(RunBold.OFF).map {
                if (it is DrawOp.Glyph) it.copy(stroke = bold.stroke) else it
            }
            assertEquals("$font, compact $compact", expected, ops(bold))
        }
    }

    /** The rectangles and the compact slash of the recorded font get no outline yet. */
    @Test
    fun theMarksStayAsTheyAre() {
        val le = FieldFixtures.layoutEnv()
        for (text in listOf("27.8", "48:00", "-9%/h")) {
            fun ops(bold: RunBold) = ValueRun.place(
                text, RECORDED, Anchor.RIGHT, X, BASELINE, ColourRole.Secondary, le, bold,
                compact = true,
            )
            val off = ops(RunBold.OFF)
            val on = ops(RunBold.of(3, RECORDED))
            assertTrue(text, off.any { it is DrawOp.Box || it is DrawOp.Poly })
            fun marks(ops: List<DrawOp>) = ops.filter { it !is DrawOp.Glyph }
            assertEquals(text, marks(off), marks(on))
        }
    }

    @Test
    fun offLeavesEveryEdgeToTheBit() {
        val off = ValueRun.place(
            "12.5", 88, Anchor.INK_RIGHT, X, BASELINE, ColourRole.Text, fake, RunBold.OFF,
        )
        assertTrue(off.filterIsInstance<DrawOp.Glyph>().all { it.stroke.toRawBits() == 0L })
        assertEquals(RunBold.OFF, RunBold.of(0, 88))
        // An edge at -0.0 stays at -0.0: no +0.0 is added where there is no outline.
        val box = TextBox(0.0, inkLeft = 0.0, inkRight = -0.0, ascent = 0.0, descent = 0.0)
        val letter = ValueRun.Part.Letter('8', box, -0.0, k = 1.0, lift = 0.0, up = -0.0, 0.0)
        for (edge in listOf(letter.l, letter.r, letter.up, letter.plainL, letter.plainR)) {
            assertEquals((-0.0).toRawBits(), edge.toRawBits())
        }
    }

    @Test
    fun theLeadGrowsByAtMostHalfTheOutlineAndIsKeptPerOutline() {
        val le = FieldFixtures.layoutEnv()
        for (text in listOf("12", "-6%", "%")) for (step in 1..BoldStroke.MAX) {
            val bold = RunBold.of(step, RECORDED)
            val off = ValueRun.lead(text, RECORDED, true, le, RunBold.OFF)
            val on = ValueRun.lead(text, RECORDED, true, le, bold)
            assertTrue("$text $step: $off $on", on >= off && on <= off + bold.stroke / 2 + EXACT)
            // The same values from an engine that never saw the other outline.
            val fresh = FieldFixtures.layoutEnv()
            val again = ValueRun.lead(text, RECORDED, true, fresh, bold)
            assertEquals(on.toRawBits(), again.toRawBits())
            val offAgain = ValueRun.lead(text, RECORDED, true, le, RunBold.OFF)
            assertEquals(off.toRawBits(), offAgain.toRawBits())
        }
        // The recorded digits reach left of their advance box: their lead grows by all of it.
        for (step in 1..BoldStroke.MAX) {
            val bold = RunBold.of(step, RECORDED)
            val off = ValueRun.lead("12", RECORDED, true, le, RunBold.OFF)
            assertTrue("$off", off > 0.0)
            val on = ValueRun.lead("12", RECORDED, true, le, bold)
            assertEquals(off + bold.stroke / 2, on, EXACT)
        }
    }

    @Test
    fun anOutlineBelowZeroIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { RunBold(-1.0) }
    }

    private fun run(text: String, size: Int, bold: RunBold): PlacedRun =
        ValueRun.run(text, size, Anchor.RIGHT, X, BASELINE, fake, bold)

    private companion object {
        const val X = 229.0
        const val BASELINE = 120.25
        const val EXACT = 1e-9

        /** A size the recorded font has every glyph of these tests at. */
        const val RECORDED = 32
    }
}

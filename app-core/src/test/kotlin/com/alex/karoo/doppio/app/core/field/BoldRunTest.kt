package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.PlacedRun
import com.alex.karoo.doppio.app.core.field.layout.RunBold
import com.alex.karoo.doppio.app.core.field.layout.ValueRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import kotlin.math.sqrt
import org.junit.Test

/**
 * A bold value run: each glyph of the font gets an outline, and its ink grows by half of it on
 * every side, by its squeeze times that above. The advances stay as they are. The rectangles
 * and the compact slash stay too, or grow with heavy marks ([BoldLook.heavyMarks]). Without an
 * outline every edge stays to the bit.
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
            val bold = RunBold.of(2, size, LIGHT)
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

    /** Without heavy marks the rectangles and the compact slash of the font stay as they are. */
    @Test
    fun theMarksStayAsTheyAre() {
        val le = FieldFixtures.layoutEnv()
        for (text in listOf("27.8", "48:00", "-9%/h")) {
            fun ops(bold: RunBold) = ValueRun.place(
                text, RECORDED, Anchor.RIGHT, X, BASELINE, ColourRole.Secondary, le, bold,
                compact = true,
            )
            val off = ops(RunBold.OFF)
            val on = ops(RunBold.of(3, RECORDED, LIGHT))
            assertTrue(text, off.any { it is DrawOp.Box || it is DrawOp.Poly })
            fun marks(ops: List<DrawOp>) = ops.filter { it !is DrawOp.Glyph }
            assertEquals(text, marks(off), marks(on))
        }
    }

    /**
     * With heavy marks a rectangle is drawn as it would be with the outline: half of it larger on
     * every side, its corners as round as the outline's. The advances stay.
     */
    @Test
    fun heavyMarksGrowTheRectanglesByHalfTheOutline() {
        val le = FieldFixtures.layoutEnv()
        for (text in listOf("27.8", "48:00")) for (step in 1..BoldStroke.MAX) {
            val bold = RunBold.of(step, RECORDED)
            assertTrue(bold.marks)
            val g = bold.stroke / 2
            fun run(bold: RunBold) =
                ValueRun.run(text, RECORDED, Anchor.RIGHT, X, BASELINE, le, bold, compact = true)
            val plain = run(RunBold.of(step, RECORDED, LIGHT))
            val heavy = run(bold)
            assertEquals(plain.left.toRawBits(), heavy.left.toRawBits())
            assertEquals(plain.right.toRawBits(), heavy.right.toRawBits())
            val off = plain.ops(ColourRole.Text).filterIsInstance<DrawOp.Box>()
            val on = heavy.ops(ColourRole.Text).filterIsInstance<DrawOp.Box>()
            assertEquals(if (text == "27.8") 1 else 2, on.size)
            for ((a, b) in off.zip(on)) {
                val at = "$text step $step"
                assertEquals(at, a.l - g, b.l, EXACT)
                assertEquals(at, a.t - g, b.t, EXACT)
                assertEquals(at, a.r + g, b.r, EXACT)
                assertEquals(at, a.b + g, b.b, EXACT)
                assertEquals(at, a.radius + g, b.radius, EXACT)
            }
            // The glyphs of the font are the same in both.
            fun glyphs(run: PlacedRun) = run.ops(ColourRole.Text).filterIsInstance<DrawOp.Glyph>()
            assertEquals(glyphs(plain), glyphs(heavy))
        }
    }

    /**
     * With heavy marks the compact slash is thicker along a row by the outline across its slant,
     * centred on its old stem; it stands on the same line and is as tall.
     */
    @Test
    fun heavyMarksThickenTheSlashAcrossItsSlant() {
        val le = FieldFixtures.layoutEnv()
        val slope = ValueRun.slash(le).slope
        for (step in 1..BoldStroke.MAX) {
            val bold = RunBold.of(step, RECORDED)
            val more = bold.stroke * sqrt(1 + slope * slope)
            fun slash(bold: RunBold) = ValueRun.place(
                "-9%/h", RECORDED, Anchor.RIGHT, X, BASELINE, ColourRole.Secondary, le, bold,
                compact = true,
            ).filterIsInstance<DrawOp.Poly>().single().pts
            val a = slash(RunBold.of(step, RECORDED, LIGHT))
            val b = slash(bold)
            val dx = listOf(-more / 2, more / 2, more / 2, -more / 2)
            for (i in 0 until 4) {
                assertEquals("x $i", a[2 * i] + dx[i], b[2 * i], EXACT)
                assertEquals("y $i", a[2 * i + 1].toRawBits(), b[2 * i + 1].toRawBits())
            }
        }
    }

    /** Heavy marks need an outline: without one no mark moves, not even by 0.0. */
    @Test
    fun heavyMarksWithoutAnOutlineChangeNothing() {
        val le = FieldFixtures.layoutEnv()
        assertEquals(RunBold.OFF, RunBold.of(0, RECORDED))
        for (text in listOf("27.8", "48:00", "-9%/h")) {
            fun ops(bold: RunBold) = ValueRun.place(
                text, RECORDED, Anchor.INK_LEFT, X, BASELINE, ColourRole.Text, le, bold,
                compact = true,
            )
            assertEquals(text, ops(RunBold.OFF), ops(RunBold(0.0, marks = true)))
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

        /** The rider's look without heavy marks. */
        val LIGHT = BoldLook.DEFAULT.copy(heavyMarks = false)
    }
}

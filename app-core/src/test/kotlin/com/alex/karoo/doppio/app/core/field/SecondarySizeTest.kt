package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.BaselineLayout
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Secondary size −3 … 3 and Secondary font on the rider's ladder ([SecondaryLadder.STEPS]). The
 * recorded cases do not show them: they run on the six sizes they were recorded with
 * ([LegacyLadder]). The sizes are literals, so a ladder that changes is noticed.
 */
class SecondarySizeTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val le = FieldFixtures.layoutEnv(FakeMetrics)
    private val header = baselineStyle.copy(layout = Layout.HEADER, secondarySize = 0)
    private val env = FieldEnv(cardsOff = false)
    private val steps = (-3..3).toList()

    /** The second value's px at −3 … 3 in a full-width cell: capitals 25 px, main 180 px. */
    private val full = listOf(25, 28, 32, 35, 53, 72, 90)

    /** The same in a half-width cell: capitals 23 px, main 94 px. */
    private val half = listOf(22, 26, 29, 32, 37, 42, 47)

    private fun spec(second: Second, cell: String, style: FieldStyle) = FieldSpec(
        cell = engine.cell(cell),
        content = FieldContent.Values(
            name = FieldName("SPEED", listOf("SPD")),
            icons = listOf(IconIds.SPEED),
            main = MainText.Text("8", live = true),
            second = second,
            nameProbe = null,
        ),
        style = style,
        env = env,
    )

    private fun text(t: String) = Second.Text(t, IconIds.AC_AVG_TIPS_SPEED, live = true)

    // The ladder.

    @Test
    fun theLadderRunsFromATenthUnderTheNameToHalfTheMain() {
        val ladder = SecondaryLadder.STEPS
        assertEquals(full, steps.map { ladder.second(it, s0 = 35, sMax = 90) })
        assertEquals(half, steps.map { ladder.second(it, s0 = 32, sMax = 47) })
    }

    /** Only a plus step takes room from the main: 90, 80, 70 % of it. */
    @Test
    fun theMainMakesRoomForPlusStepsOnly() {
        val ladder = SecondaryLadder.STEPS
        assertEquals(listOf(1.0, 1.0, 1.0, 1.0, 0.9, 0.8, 0.7), steps.map(ladder::mainShare))
        assertEquals(0.7, ladder.leastShare, 0.0)
    }

    @Test
    fun aStoredSizeIsItsStep() {
        assertEquals(steps, SecondarySize.entries.map { it.step })
        assertEquals(SecondarySize.DEFAULT, SecondarySize.entries.single { it.step == 0 })
    }

    // Header.

    @Test
    fun headerDrawsTheSecondValueAtItsStep() {
        for ((cell, px) in listOf("478x200" to full, "238x148" to half)) {
            val drawn = steps.map { step ->
                val fit = engine.plan(spec(text("5"), cell, header.copy(secondarySize = step))).fit
                assertEquals("$cell $step", 0, fit.stepDown)
                fit.second
            }
            assertEquals(cell, px, drawn)
        }
    }

    /**
     * A second value too long for its line steps down a size at a time to 0 at most, from the
     * rider's plus step; at 0 or a minus step it keeps its size and loses its decimals.
     */
    @Test
    fun aLongSecondStepsDownToZeroAtMost() {
        val texts = (1..14).map { "8".repeat(it) + ".5" }
        for (cell in listOf("478x200", "238x148", "478x148")) {
            for (step in steps) {
                val style = header.copy(secondarySize = step)
                val downs = texts.map { engine.plan(spec(text(it), cell, style)).fit.stepDown }
                val at = "$cell $step: $downs"
                assertTrue(at, downs.all { it in 0..maxOf(step, 0) })
                if (step <= 0) assertEquals(at, List(texts.size) { 0 }, downs)
            }
        }
    }

    /**
     * The narrow face keeps the value face's digit height: at 0 its digits are as tall as the
     * name's capitals, so it is drawn at the name's size. Its glyphs are in the label face, the
     * main's stay in the value face.
     */
    @Test
    fun headerDrawsTheNarrowFaceAtTheValueFacesHeight() {
        for ((cell, name) in listOf("478x200" to 36, "238x148" to 33)) {
            val style = header.copy(secondaryFont = SecondaryFont.NARROW)
            val plan = engine.plan(spec(text("21.5"), cell, style))
            assertEquals(cell, name, plan.fit.second)
            val glyphs = plan.ops.filterIsInstance<DrawOp.Glyph>()
            val second = glyphs.filter { it.role == ColourRole.Secondary }
            assertEquals(cell, "21.5", second.joinToString("") { "${it.ch}" })
            assertTrue(cell, second.all { it.face == Face.LABEL && it.size == name.toDouble() })
            val main = glyphs.filter { it.role == ColourRole.Text }
            assertTrue(cell, main.all { it.face == Face.VALUE })
            assertTrue(cell, plan.ops.none { it is DrawOp.Box && it.role == ColourRole.Secondary })
        }
    }

    /** A zone chip keeps its own face and the value face's size. */
    @Test
    fun aZoneChipKeepsItsFaceInTheNarrowStyle() {
        val zone = Second.Zone(3, 5, ZoneKind.HR, "ZONE", IconIds.HR_HEART, live = true)
        for (layout in Layout.entries) {
            val style = header.copy(layout = layout)
            val value = engine.plan(spec(zone, "478x200", style))
            val narrow =
                engine.plan(spec(zone, "478x200", style.copy(secondaryFont = SecondaryFont.NARROW)))
            assertEquals(layout.name, value, narrow)
        }
    }

    // Baseline.

    private fun baselineSecond(cell: String, step: Int, font: SecondaryFont): Int {
        val style = baselineStyle.copy(secondarySize = step, secondaryFont = font)
        return BaselineLayout.fit(engine.cell(cell), "8", text("5"), style, env, le).second
    }

    /** Beside a main at its native size the second value is as tall as Header's at each step. */
    @Test
    fun baselineSetsTheSecondValueAsHeadersBesideANativeMain() {
        for ((cell, px) in listOf("478x200" to full, "238x148" to half)) {
            assertEquals(cell, px, steps.map { baselineSecond(cell, it, SecondaryFont.VALUE) })
        }
    }

    @Test
    fun baselineDrawsTheNarrowFaceAtTheValueFacesHeight() {
        assertEquals(36, baselineSecond("478x200", 0, SecondaryFont.NARROW))
        assertEquals(33, baselineSecond("238x148", 0, SecondaryFont.NARROW))
        val style = baselineStyle.copy(secondaryFont = SecondaryFont.NARROW)
        val plan = engine.plan(spec(text("21.5"), "478x200", style))
        val second = plan.ops.filterIsInstance<DrawOp.Glyph>().filter {
            it.role == ColourRole.Secondary
        }
        assertEquals("21.5", second.joinToString("") { "${it.ch}" })
        assertTrue(second.all { it.face == Face.LABEL })
    }

    /** The one main size of a cell is made at the style's size and font. */
    @Test
    fun theOneMainSizeFollowsTheSizeAndTheFont() {
        val cell = engine.cell("238x148")
        val same = baselineStyle.copy(mainSize = MainSize.SAME)
        val mains = steps.map { engine.sameMainSize(cell, same.copy(secondarySize = it), env) }
        assertEquals(mains.sortedDescending(), mains)
        assertTrue("$mains", mains.first() > mains.last())
    }
}

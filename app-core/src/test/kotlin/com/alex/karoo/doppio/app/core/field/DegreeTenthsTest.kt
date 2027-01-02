package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A temperature of the body as a second value (KE-240): it keeps its tenth in every cell where it
 * has room with it, and is drawn in whole degrees only where it would not be drawn at all.
 */
class DegreeTenthsTest {
    private val engine = FieldFixtures.engine(FakeMetrics)

    private fun values(main: String, second: String) = FieldContent.Values(
        name = FieldName("CORE TEMP", listOf("CORE")),
        icons = listOf(IconIds.TP_CORE),
        main = MainText.Text(main, live = true),
        second = Second.Text(second, live = true, icon = IconIds.TP_MAX_CORE),
        nameProbe = null,
    )

    private fun plan(content: FieldContent, cell: String, style: FieldStyle): FieldPlan =
        engine.plan(FieldSpec(engine.cell(cell), content, style, FieldEnv(cardsOff = false)))

    private fun plan(main: String, second: String, cell: String, style: FieldStyle): FieldPlan =
        plan(values(main, second), cell, style)

    private fun drawn(plan: FieldPlan): String = plan.ops.filterIsInstance<DrawOp.Glyph>()
        .filter { it.role == ColourRole.Secondary }.joinToString("") { it.ch.toString() }

    /** Every cell, both layouts: the tenth is there, or the field had no room for it. */
    @Test
    fun theTenthGoesLast() {
        val seen = mutableMapOf<String, Int>()
        for (layout in Layout.entries) for (size in -3..3) for (row in CellTableGen.all) {
            val style = baselineStyle.copy(layout = layout, secondarySize = size)
            for ((main, second, whole) in listOf(
                Triple("38.4°", "38.9°", "39°"), Triple("101.1°", "102.0°", "102°"),
            )) {
                val at = "$layout ${row.key} size $size $second"
                val fit = plan(main, second, row.key, style).fit
                val short = plan(main, whole, row.key, style).fit
                val kind = when (fit.secondText) {
                    second -> "tenths"
                    whole -> "whole"
                    null -> "none"
                    else -> error("$at: ${fit.secondText}")
                }
                if (kind == "none") assertEquals("$at: $whole has room", null, short.secondText)
                seen.merge("$layout $kind", 1, Int::plus)
            }
        }
        for (layout in Layout.entries) assertTrue("$seen", seen.getValue("$layout tenths") > 0)
        assertTrue("$seen", "BASELINE whole" in seen)
    }

    /**
     * A card of a Trio is narrower than any cell, and its second value comes down to the smallest
     * size there is: with its tenth, as long as one of the sizes has room for it.
     */
    @Test
    fun aCardTriesEverySizeWithTheTenthFirst() {
        var whole = 0
        var tenths = 0
        val cells = CellTableGen.all.filter { it.w == SpecialCell.W }.map { it.key }
        for (key in cells) for (font in SecondaryFont.entries) for (bold in listOf(0, 3)) {
            for ((main, text) in listOf("38.4°" to "38.9°", "101.1°" to "102.0°")) {
                val cards = FieldContent.Cards(List(3) { values(main, text) })
                val shown = (-3..3).map { size ->
                    val style = baselineStyle.copy(
                        layout = Layout.HEADER, secondarySize = size, secondaryFont = font,
                        secondBold = bold,
                    )
                    plan(cards, key, style).cards.map { it.plan.fit.secondText }.distinct().single()
                }
                val at = "$key $font bold $bold $shown"
                val largest = shown.lastIndexOf(text)
                assertTrue(at, shown.take(largest + 1).all { it == text })
                assertTrue("a larger size tries the smaller ones: $at", largest in listOf(-1, 6))
                if (largest < 0) whole++ else tenths++
            }
        }
        assertTrue("$tenths with the tenth, $whole without", tenths > 0)
    }

    /** The sign is smaller than the value's other glyphs, and its top is where the font has it. */
    @Test
    fun theDegreeSignIsSmallAndAtTheTop() {
        for (cell in CellTableGen.all) for (font in SecondaryFont.entries) {
            val style = baselineStyle.copy(secondaryFont = font)
            val glyphs = plan("38.4°", "38.9°", cell.key, style).ops
                .filterIsInstance<DrawOp.Glyph>().groupBy { it.role }
            for (run in glyphs.values) {
                val digit = run.first { it.ch == '8' }
                val sign = run.single { it.ch == '°' }
                assertEquals(cell.key, 0.65, sign.size / digit.size, 0.02)
                fun top(size: Double) = FakeMetrics.text(sign.face, size, "°").ascent
                val top = sign.baseline - top(sign.size)
                assertEquals(cell.key, digit.baseline - top(digit.size), top, 1e-9)
                assertTrue(cell.key, sign.x > digit.x)
            }
        }
    }

    /** What the fit says is what is drawn. */
    @Test
    fun theTextIsDrawnAsItFits() {
        for (row in CellTableGen.all) {
            val plan = plan("101.1°", "102.0°", row.key, baselineStyle)
            val text = plan.fit.secondText.orEmpty().replace(".", "")
            assertEquals(row.key, text, drawn(plan).replace(".", ""))
        }
    }

    /** A plain number still loses its decimals first: nothing else about the fit changed. */
    @Test
    fun aPlainNumberGivesItsDecimalsUpFirst() {
        val fits = CellTableGen.all.map { plan("142.5", "139.5", it.key, baselineStyle).fit }
        assertTrue(fits.any { it.secondText == "140" })
    }
}

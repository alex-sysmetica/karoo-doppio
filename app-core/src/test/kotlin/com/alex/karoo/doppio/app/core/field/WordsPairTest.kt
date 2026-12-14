package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A pair whose main has no number and shows the Karoo's word for the cause, such as HR before the
 * strap is on: it keeps its second icon, and its second value, "--" without a number, where there
 * is room (owner, 2026-12-14, KE-122). It needs no fixture.
 */
class WordsPairTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val icon = IconIds.AC_AVG_TIPS_SPEED
    private val live = Second.Text("136", icon, live = true)
    private val zone = Second.Zone(3, 5, ZoneKind.HR, "ZONE", icon, live = true)

    private fun plan(
        key: String,
        second: Second,
        layout: Layout,
        words: String = "No Sensor",
        main: MainText = MainText.Words(words),
        order: IconOrder = IconOrder.MAIN_FIRST,
    ): FieldPlan = engine.plan(
        FieldSpec(
            cell = engine.cell(key),
            content = FieldContent.Values(
                name = FieldName("HR", emptyList()),
                icons = listOf(IconIds.HR_HEART),
                main = main,
                second = second,
                nameProbe = NameProbe("142", "136"),
            ),
            style = baselineStyle.copy(layout = layout, iconOrder = order),
            env = FieldEnv(cardsOff = false),
        ),
    )

    private fun icons(plan: FieldPlan) = plan.ops.filterIsInstance<DrawOp.Icon>()

    private fun words(plan: FieldPlan, text: String = "No Sensor") =
        plan.ops.filterIsInstance<DrawOp.Line>().single { it.text == text }

    private fun second(plan: FieldPlan) =
        plan.ops.filterIsInstance<DrawOp.Glyph>().filter { it.role == ColourRole.Secondary }

    /**
     * In every cell and both layouts, with a number, without one and in a blip. Not a chip in
     * Header: the fake font's words are too tall to stand under one, so the field falls back to
     * the header without it, which no cell does with the device's fonts.
     */
    @Test
    fun bothIconsShowInEveryCell() {
        for (m in CellTableGen.all) for (layout in Layout.entries) {
            for (value in listOf(live, zone, Second.Missing(icon), Second.Held(live))) {
                if (value == zone && layout == Layout.HEADER) continue
                val roles = icons(plan(m.key, value, layout)).map { it.role }
                val at = "${m.key} $layout $value"
                assertEquals(at, listOf(ColourRole.MainIcon, ColourRole.Secondary), roles)
            }
        }
    }

    /** Baseline: the icons and the name do not move when the main's number comes. */
    @Test
    fun theHeaderIsThePairsInBaseline() {
        for (order in IconOrder.entries) for (value in listOf(live, Second.Missing(icon))) {
            val number = MainText.Text("142", live = true)
            val pair = plan("238x126", value, Layout.BASELINE, main = number, order = order)
            val kept = plan("238x126", value, Layout.BASELINE, order = order)
            fun header(plan: FieldPlan) = plan.ops.takeWhile { it !is DrawOp.Glyph }
            assertEquals(header(pair), header(kept) - words(kept))
        }
    }

    /** Baseline: the second value is left of the words, on their baseline, inside the cell. */
    @Test
    fun theSecondValueIsLeftOfTheWordsInBaseline() {
        for (m in CellTableGen.all) for (value in listOf(live, Second.Missing(icon))) {
            val plan = plan(m.key, value, Layout.BASELINE)
            val line = words(plan)
            val glyphs = second(plan)
            val text = if (value == live) "136" else "--"
            assertEquals(m.key, text, glyphs.map { it.ch }.joinToString(""))
            assertEquals(m.key, text, plan.fit.secondText)
            assertTrue(m.key, glyphs.all { it.x >= 0 && it.x < line.x })
            assertTrue(m.key, glyphs.all { it.baseline == line.baseline })
            assertTrue(m.key, plan.fit.second >= 28)
            assertEquals(m.key, 0, plan.fit.main)
        }
    }

    /** Header: the "--" is on the second value's own line, over the words. */
    @Test
    fun dashesAreOnTheSecondLineInHeader() {
        for (m in CellTableGen.all) for (value in listOf(Second.Missing(icon), Second.Held(live))) {
            val plan = plan(m.key, value, Layout.HEADER)
            assertEquals(m.key, "--", second(plan).map { it.ch }.joinToString(""))
            assertTrue(m.key, second(plan).all { it.baseline < words(plan).baseline })
        }
    }

    /** Baseline: words as wide as the cell leave no room: the value goes, its icon stays. */
    @Test
    fun longWordsLeaveTheIconAlone() {
        val long = "No GPS Signal here"
        val plan = plan("238x126", live, Layout.BASELINE, words = long)
        assertEquals(emptyList<DrawOp>(), second(plan))
        assertEquals(null, plan.fit.secondText)
        assertEquals(0, plan.fit.second)
        assertEquals(2, icons(plan).size)
        words(plan, long)
    }
}

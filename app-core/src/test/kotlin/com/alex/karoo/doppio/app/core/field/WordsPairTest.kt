package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A pair whose main has no number and shows the Karoo's word for the cause, such as HR before the
 * strap is on: it keeps its second icon, and its second value, "--" without a number, where there
 * is room (KE-122). It needs no fixture.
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
        style: FieldStyle = baselineStyle,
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
            style = style.copy(layout = layout, iconOrder = order),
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
            assertTrue(m.key, plan.fit.second >= 25)
            assertEquals(m.key, 0, plan.fit.main)
        }
    }

    /**
     * Baseline: beside words of any length a second value keeps its size, or stays out, whatever
     * its digits: their ink starts at different places, and a '4' reaches furthest left. In every
     * cell, at every Secondary size, in both fonts, with and without an outline (KE-155).
     */
    @Test
    fun aTickingSecondValueKeepsItsSizeBesideWords() {
        val shapes = listOf("#", "#0", "#00", "#000", "#.0", "#0.0", "#:00", "#0:00", "-#.0")
        val styles = (-3..3).flatMap { step ->
            SecondaryFont.entries.flatMap { font ->
                listOf(0, BoldStroke.MAX).map {
                    baselineStyle.copy(secondarySize = step, secondaryFont = font, secondBold = it)
                }
            }
        }
        var shown = 0
        var smaller = 0
        for (m in CellTableGen.all) for (style in styles) for (shape in shapes) {
            for (text in listOf("No", "No Lap", "No Sensor")) {
                val sizes = ('1'..'9').map { digit ->
                    val value = live.copy(text = shape.replace('#', digit))
                    plan(m.key, value, Layout.BASELINE, words = text, style = style).fit.second
                }
                val where = "${m.key}, $shape beside '$text', ${style.secondarySize}, " +
                    "${style.secondaryFont}, ${style.secondBold}: $sizes"
                assertEquals(where, 1, sizes.toSet().size)
                val number = MainText.Text("142", live = true)
                val pair = plan(
                    m.key, live.copy(text = shape.replace('#', '1')), Layout.BASELINE,
                    main = number, style = style,
                )
                if (sizes[0] > 0) shown++
                if (sizes[0] in 1 until pair.fit.second) smaller++
            }
        }
        // It proves something only where the room beside the words decides the size.
        assertTrue("$shown shown, $smaller smaller than the pair's", smaller > 0)
    }

    /** Baseline: beside words a second value gets as small as 25 px, never smaller (KE-155). */
    @Test
    fun aSecondValueBesideWordsGoesDownTo25Px() {
        val sizes = mutableSetOf<Int>()
        for (m in CellTableGen.all) for (length in 1..20) {
            for (digits in 1..12) {
                val value = live.copy(text = "1".repeat(digits))
                val fit = plan(m.key, value, Layout.BASELINE, words = "N".repeat(length)).fit
                if (fit.second > 0) sizes += fit.second
            }
        }
        assertEquals("$sizes", 25, sizes.min())
    }

    /**
     * Baseline: a word that yields goes once the second value has a number, also in a blip: the
     * field is the pair's with "--" for its main. Without a number, and in Header, it stays; so
     * does any other word (KE-155).
     */
    @Test
    fun aWordThatYieldsMakesRoomForTheSecondValue() {
        val lap = MainText.Words("No Laps Yet", yields = true)
        val stays = MainText.Words("No Laps Yet")
        for (m in CellTableGen.all) for (value in listOf(live, zone, Second.Held(live))) {
            fun baseline(main: MainText) = plan(m.key, value, Layout.BASELINE, main = main)
            fun header(main: MainText) = plan(m.key, value, Layout.HEADER, main = main)
            assertEquals("${m.key} $value", baseline(MainText.Dashes), baseline(lap))
            assertEquals("${m.key} $value", header(stays), header(lap))
            words(baseline(stays), "No Laps Yet")
        }
        for (m in CellTableGen.all) for (layout in Layout.entries) {
            words(plan(m.key, Second.Missing(icon), layout, main = lap), "No Laps Yet")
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

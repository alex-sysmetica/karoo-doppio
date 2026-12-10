package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Where Bold main value and Bold second value draw an outline, over [FakeMetrics]: on each glyph
 * of the main ([ColourRole.Text]) at the main's step, and on each glyph of the second value
 * ([ColourRole.Secondary]) at its own, "--" included. Names, words and zone chips are no glyphs
 * and get none: their outlines stay as they are.
 */
class BoldPlanTest {
    @Test
    fun eachValueGlyphHasItsOwnStepsOutline() {
        for ((mainBold, secondBold) in listOf(3 to 3, 1 to 3, 3 to 0, 0 to 2)) {
            val glyphs = plans(mainBold, secondBold).flatMap { it.ops }
                .filterIsInstance<DrawOp.Glyph>()
            assertTrue(glyphs.any { it.role == ColourRole.Secondary && it.ch == '-' })
            for (glyph in glyphs) {
                val step = when (glyph.role) {
                    ColourRole.Text -> mainBold
                    ColourRole.Secondary -> secondBold
                    else -> error("a glyph in ${glyph.role}: $glyph")
                }
                val stroke = BoldStroke.stroke(step, glyph.size.toInt())
                assertEquals("$mainBold/$secondBold: $glyph", stroke, glyph.stroke, 0.0)
            }
        }
    }

    /**
     * Under a cap every value glyph's outline is the share of its size, but never more than the
     * cap; and some outline is held.
     */
    @Test
    fun aCapHoldsEveryValuesOutline() {
        val look = BoldLook.DEFAULT.copy(capPx = BoldLooks.CAP)
        val glyphs = plans(3, 2, BoldLooks.rules(look)).flatMap { it.ops }
            .filterIsInstance<DrawOp.Glyph>()
        var held = 0
        for (glyph in glyphs) {
            val step = if (glyph.role == ColourRole.Text) 3 else 2
            val share = BoldStroke.stroke(step, glyph.size.toInt())
            assertEquals("$glyph", minOf(share, BoldLooks.CAP), glyph.stroke, 0.0)
            if (share > BoldLooks.CAP) held++
        }
        assertTrue("no outline reached the cap", held > 0)
    }

    @Test
    fun namesWordsAndChipsKeepTheirOutlines() {
        fun outlines(plans: List<FieldPlan>) =
            plans.flatMap { it.ops }.filterIsInstance<DrawOp.Line>().map { it.outline }.toSet()
        val off = outlines(plans(0, 0))
        assertTrue("$off", off.any { it > 0 })
        assertEquals(off, outlines(plans(3, 3)))
    }

    @Test
    fun aStepOutsideZeroToThreeMakesNoStyle() {
        for ((main, second) in listOf(-1 to 0, 4 to 0, 0 to -1, 0 to 4)) {
            val made = runCatching { baselineStyle.copy(mainBold = main, secondBold = second) }
            assertTrue("$main/$second", made.exceptionOrNull() is IllegalArgumentException)
        }
    }

    private fun plans(
        mainBold: Int,
        secondBold: Int,
        rules: SecondaryRules = SecondaryRules.CURRENT,
    ): List<FieldPlan> {
        val engine = FieldFixtures.engine(FakeMetrics)
        val header = baselineStyle.copy(layout = Layout.HEADER, side = Side.RIGHT)
        val styles = listOf(
            baselineStyle,
            baselineStyle.copy(mainSize = MainSize.SAME),
            header,
            header.copy(line = Line.ABOVE),
        ).map { it.copy(mainBold = mainBold, secondBold = secondBold, secondaryRules = rules) }
        return CellTableGen.all.flatMap { m ->
            val cell = engine.cell(m.key)
            styles.flatMap { style ->
                val specs = contents.map { FieldSpec(cell, it, style, FieldEnv(false)) } +
                    extras.map { (content, extra) ->
                        FieldSpec(cell, content, style, FieldEnv(false, extra = extra))
                    }
                specs.flatMap { listOf(engine.plan(it), engine.safePlan(it)) }
            }
        }
    }

    private companion object {
        val text = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)
        val zone = Second.Zone(6, 7, ZoneKind.POWER, "ZONE", IconIds.LAP_AVG_POWER, live = true)
        val live = MainText.Text("27.8", live = true)

        fun pair(main: MainText, second: Second?) = FieldContent.Values(
            name = FieldName("LAP AVG SPEED", listOf("LAP SPEED")),
            icons = listOf(IconIds.SPEED),
            main = main,
            second = second,
            nameProbe = NameProbe("27.8", "21.5"),
        )

        val contents: List<FieldContent> = listOf(
            pair(live, text),
            pair(live, second = null),
            pair(live, zone),
            pair(MainText.Dashes, text),
            pair(MainText.Words("No Sensor"), text),
            pair(live, Second.Held(text)),
            pair(live, Second.Held(zone)),
            pair(live, Second.Missing(IconIds.AC_AVG_TIPS_SPEED)),
            FieldContent.Unset(
                FieldName("BLEND 1", emptyList()), IconIds.DP_GLYPH,
                "Open Doppio to configure it", "Open Doppio",
            ),
        )

        val extras: List<Pair<FieldContent, FieldExtra>> = listOf(
            FieldContent.Values(
                name = FieldName("WIND", emptyList()),
                icons = listOf(IconIds.WIND),
                main = MainText.Text("18", live = true),
                second = Second.Text("-2", IconIds.WIND, live = true),
            ) to FieldExtra.WindDial(200.0),
            FieldContent.Values(
                name = FieldName("GEAR RATIO", emptyList()),
                icons = emptyList(),
                main = MainText.Text("2.94", live = true),
                second = Second.Text("17", icon = null, live = true),
            ) to FieldExtra.GearLadder(cogs = 12, current = 6, mainPx = 60),
        )
    }
}

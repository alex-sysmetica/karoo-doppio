package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One value, one main size in every Header preset (KE-105): a Header field draws its main at the
 * smaller of the sizes it gets with its second value below and above the name, in the same cell
 * ([SecondaryRules.linesAlike]). Header has no Same for all: under it, a Header field is
 * planned at Per field. The one exception is a second value with a "/" that comes down on one line
 * alone ([SlashSecondTest]).
 */
class HeaderOneMainSizeTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val header = baselineStyle.copy(layout = Layout.HEADER)
    private val env = FieldEnv(cardsOff = false)
    private val cells = listOf("238x126", "236x125", "238x148", "474x125", "478x148")
    private val seconds = listOf("45:07", "21.5", "188")

    private fun main(cell: String, second: String, style: FieldStyle): Int =
        plan(cell, second, style).fit.main

    private fun plan(
        cell: String,
        second: String,
        style: FieldStyle,
        engine: FieldEngine = this.engine,
    ): FieldPlan = engine.plan(
        FieldSpec(
            cell = engine.cell(cell),
            content = FieldContent.Values(
                name = FieldName("SPEED", listOf("SPD")),
                icons = listOf(IconIds.SPEED),
                main = MainText.Text("12:34", live = true),
                second = Second.Text(second, IconIds.AC_AVG_TIPS_SPEED, live = true),
                nameProbe = null,
            ),
            style = style,
            env = env,
        ),
    )

    @Test
    fun aValueHasOneMainSizeInEveryHeaderPreset() {
        for (cell in cells) {
            for (second in seconds) {
                // Both faces of the second value: the Header presets start with the narrow one.
                for (font in SecondaryFont.entries) {
                    val below = header.copy(secondaryFont = font)
                    val aboveInFont = main(cell, second, below.copy(line = Line.ABOVE))
                    assertEquals("$cell, $second, $font", aboveInFont, main(cell, second, below))
                }
            }
        }
    }

    /** Without the rule a main is as large or larger: the rule only shrinks, and only some. */
    @Test
    fun withoutTheRuleTheMainBelowTheNameGrowsBesideTheSecondValue() {
        val off = object : SecondaryRules by SecondaryRules.CURRENT {
            override val linesAlike: Boolean = false
        }
        var larger = 0
        for (cell in cells) {
            for (second in seconds) {
                val ruled = main(cell, second, header)
                val free = main(cell, second, header.copy(secondaryRules = off))
                assertTrue("$cell, $second: $ruled > $free", ruled <= free)
                if (free > ruled) larger++
            }
        }
        assertTrue("the rule changes no cell", larger > 0)
    }

    /**
     * A second value that ticks moves nothing but its own ink sideways, in both lines: the main,
     * the name, the icons and its own baseline and size stay. Above the name the fit reads how
     * far the text reaches below its line: here, as in the Karoo's font, the digits with a round
     * bottom reach lower than the others. Each text has an engine of its own: one engine keeps the
     * first text's fit for every text of that shape, and would hide a fit that reads the digits.
     */
    @Test
    fun aTickingSecondValueMovesNothingElse() {
        val texts = listOf("147", "148", "141", "150", "777")
        val engines = texts.associateWith { FieldFixtures.engine(RoundDigits) }
        val shown = mutableSetOf<Line>()
        for (cell in cells) {
            for (line in Line.entries) for (font in SecondaryFont.entries) {
                val style = header.copy(line = line, secondaryFont = font)
                val still = texts.map { text ->
                    val plan = plan(cell, text, style, engines.getValue(text))
                    val (second, rest) = plan.ops.partition {
                        it is DrawOp.Glyph && it.role == ColourRole.Secondary
                    }
                    val lines = second.map { it as DrawOp.Glyph }.map { it.baseline to it.size }
                    Triple(plan.fit.copy(secondText = null), rest, lines)
                }
                val where = "$cell, $line, $font"
                for (other in still) assertEquals(where, still[0], other)
                if (still[0].third.isNotEmpty()) shown += line
            }
        }
        assertEquals("no second value to tick", Line.entries.toSet(), shown)
    }

    /** Digits with a round bottom reach below the line; the others stand on it. */
    private object RoundDigits : FieldMetrics by FakeMetrics {
        override fun text(face: Face, sizePx: Double, text: String): TextBox {
            val box = FakeMetrics.text(face, sizePx, text)
            val round = text.any { it in ROUND } || '/' in text
            return box.copy(descent = if (round) box.descent else 0.0)
        }

        private const val ROUND = "03568"
    }

    /**
     * Header has no Same for all: under it a Header field has the plan it has under Per field,
     * the whole plan, in every cell, and no Same size. No field here has a wind dial or a gear
     * ladder: their pair is a Baseline pair in every style.
     */
    @Test
    fun sameForAllPlansAsPerField() {
        val name = FieldName("LAP AVG SPEED", listOf("LAP SPEED"))
        fun values(main: MainText, second: Second?) =
            FieldContent.Values(name, listOf(IconIds.SPEED), main, second)
        val live = MainText.Text("12:34", live = true)
        val text = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)
        val zone = Second.Zone(3, 5, ZoneKind.HR, "ZONE", IconIds.HR_HEART, live = true)
        val words = MainText.Words("No Sensor")
        val contents = listOf(
            values(live, text),
            values(MainText.Dashes, text),
            values(live, zone),
            values(live, Second.Held(text)),
            values(live, Second.Missing(IconIds.HR_HEART)),
            values(live, null),
            values(MainText.Dashes, null),
            values(words, text),
            values(words, Second.Missing(IconIds.HR_HEART)),
            FieldContent.Unset(name, IconIds.DP_GLYPH, "Open Doppio to set it", "Open Doppio"),
        )
        val styles = Line.entries.flatMap { line ->
            SecondaryFont.entries.flatMap { font ->
                (-3..3).map { header.copy(line = line, secondaryFont = font, secondarySize = it) }
            }
        }
        for (row in CellTableGen.all) {
            val cell = engine.cell(row.key)
            for (style in styles) {
                for (content in contents) {
                    val where = "${row.key}, ${style.line}, ${style.secondaryFont}, " +
                        "${style.secondarySize}: $content"
                    val plans = MainSize.entries.map {
                        engine.plan(FieldSpec(cell, content, style.copy(mainSize = it), env))
                    }
                    assertEquals(where, plans[0], plans[1])
                    assertNull(where, plans[0].fit.sameSize)
                }
            }
        }
    }

    /**
     * The second value too is one size in both lines, at every Secondary size: only Secondary
     * size changes it ([SecondaryRules.linesAlike]).
     */
    @Test
    fun theSecondValueIsOneSizeInBothLines() {
        for (cell in cells) {
            for (step in -3..3) {
                val style = header.copy(secondarySize = step)
                val fits = Line.entries.map { fit(cell, "45:07", style.copy(line = it)) }
                val where = "$cell, $step"
                assertEquals(where, fits[0].main, fits[1].main)
                // Where a line has no room for the second value at all, the mains are shared
                // alone: a second value is never dropped for the other line's sake.
                if (fits.any { it.second == 0 }) continue
                assertEquals(where, fits[0].second, fits[1].second)
                assertEquals(where, fits[0].stepDown, fits[1].stepDown)
            }
        }
    }

    private fun fit(cell: String, second: String, style: FieldStyle): FitInfo =
        plan(cell, second, style).fit
}

package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One value, one main size in every Header preset (owner, 2026-12-09, KE-105): under Main size
 * Per field, a Header field draws its main at the smaller of the sizes it gets with its second
 * value below and above the name, in the same cell ([SecondaryRules.oneMainSize]). The recorded
 * rules keep the mock's sizes, and Same for all keeps its own size.
 */
class HeaderOneMainSizeTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val header = baselineStyle.copy(layout = Layout.HEADER, side = Side.RIGHT)
    private val env = FieldEnv(cardsOff = false)
    private val cells = listOf("238x126", "236x125", "238x148", "474x125", "478x148")
    private val seconds = listOf("45:07", "21.5", "188")

    private fun main(
        cell: String,
        second: String,
        style: FieldStyle,
        engine: FieldEngine = this.engine,
    ): Int = engine.plan(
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
    ).fit.main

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
            override val oneMainSize: Boolean = false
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
     * A second value that ticks keeps the main's size, in both lines, though above the name the
     * fit reads how far the text reaches below its line: here, as in the Karoo's font, the digits
     * with a round bottom reach lower than the others.
     */
    @Test
    fun aTickingSecondValueKeepsTheMainsSize() {
        val ticking = FieldFixtures.engine(RoundDigits)
        for (cell in cells) {
            for (line in Line.entries) {
                val style = header.copy(line = line)
                val sizes = listOf("147", "148", "141", "150").map { main(cell, it, style, ticking) }
                assertEquals("$cell, $line: $sizes", 1, sizes.toSet().size)
            }
        }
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

    /** Same for all draws one size in both lines too ([SecondaryRules.linesAlike]). */
    @Test
    fun sameForAllIsOneSizeInBothLines() {
        val same = header.copy(mainSize = MainSize.SAME)
        for (cell in cells) {
            val below = main(cell, "45:07", same)
            assertEquals(cell, below, main(cell, "45:07", same.copy(line = Line.ABOVE)))
        }
    }

    /**
     * The second value too is one size in both lines, at every Secondary size and under both Main
     * sizes: only Secondary size changes it ([SecondaryRules.linesAlike]).
     */
    @Test
    fun theSecondValueIsOneSizeInBothLines() {
        for (cell in cells) {
            for (step in -3..3) {
                for (size in MainSize.entries) {
                    val style = header.copy(secondarySize = step, mainSize = size)
                    val fits = Line.entries.map { fit(cell, "45:07", style.copy(line = it)) }
                    val where = "$cell, $step, $size"
                    assertEquals(where, fits[0].main, fits[1].main)
                    // Where a line has no room for the second value at all, the mains are shared
                    // alone: a second value is never dropped for the other line's sake.
                    if (fits.any { it.second == 0 }) continue
                    assertEquals(where, fits[0].second, fits[1].second)
                    assertEquals(where, fits[0].stepDown, fits[1].stepDown)
                }
            }
        }
    }

    private fun fit(cell: String, second: String, style: FieldStyle): FitInfo = engine.plan(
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
    ).fit
}

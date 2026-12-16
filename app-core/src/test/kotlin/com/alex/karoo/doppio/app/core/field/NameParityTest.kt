package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.HeaderOptions
import com.alex.karoo.doppio.app.core.field.layout.NameLayout
import com.alex.karoo.doppio.app.core.field.layout.NameLines
import com.alex.karoo.doppio.app.core.field.layout.NameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every field name of every language, in a cell of each label size, beside no, one and two icons:
 * what becomes of it, its lines, their sizes and places, as recorded in `names.jsonl.gz`. The
 * lines of a Japanese name that breaks in the middle are [CjkWrapTest]'s.
 */
class NameParityTest {
    @Test
    fun everyNameIsLaidOutAsRecorded() = FieldFixtures.read(FieldFixtures.NAMES) { gz ->
        val engine = FieldFixtures.engine()
        val le = FieldFixtures.layoutEnv()
        var passed = 0
        val failed = mutableListOf<String>()
        FixtureLoader.names(gz).filter { !it.cjkWrap }.forEach { case ->
            val options = case.options()
            val was = NameLines.layout(
                engine.cell(case.cellKey), case.name, case.icons, options, le,
            )
            val lines = diffs(case, was)
            if (lines.isEmpty()) passed++
            else failed += case.id + lines.joinToString("\n    ", "\n    ")
        }
        println("NameParityTest: $passed passed, ${failed.size} failed")
        assertEquals(failed.take(12).joinToString("\n  ", "\n  "), 0, failed.size)
        assertTrue("no name in the fixtures", passed > 0)
    }

    /**
     * What the engine answers outside a plan: the name's lines as a Baseline field draws them
     * beside the icons that field has, on every recorded fit of a pair with a main value.
     */
    @Test
    fun nameLinesAreABaselineFields() = FieldFixtures.read(FieldFixtures.FITS) { gz ->
        val engine = FieldFixtures.engine()
        val seen = mutableMapOf<Pair<LongNames, Boolean>, Int>()
        FixtureLoader.fits(gz).filterIsInstance<FitCase>().filter { it.isPlan }.forEach { case ->
            val style = case.case.style
            val values = case.case.content as? FieldContent.Values ?: return@forEach
            val second = values.second ?: return@forEach
            if (style.layout != Layout.BASELINE || values.main is MainText.Words) return@forEach
            val secondIcon = when (second) {
                is Second.Text -> second.icon
                is Second.Zone -> second.icon
                is Second.Missing, is Second.Held -> null
            }
            val drawn = case.out.secText != null && secondIcon != null
            val icons = values.icons.size + if (drawn) 1 else 0
            val cell = engine.cell(case.case.cellKey)
            val lines =
                engine.nameLines(cell, values.name, icons, style.longNames, style.secondaryRules)
            assertEquals(case.id, case.out.name, lines.joinToString("\n"))
            seen.merge(style.longNames to (case.out.name != values.name.full), 1, Int::plus)
        }
        println("NameParityTest: name lines of Baseline fields, changed or not: $seen")
        // Both ways of a long name, each with names that fit and names that do not.
        assertEquals(LongNames.entries.size * 2, seen.size)
    }

    private fun diffs(case: NameCase, was: NameLayout): List<String> = Diff().apply {
        same("how", HOW.getValue(case.how), was.how)
        near("room", case.room, was.room)
        near("left", case.left, was.left)
        same("overflow", case.overflow, was.overflow)
        same("lines", case.lines.map { it.text }, was.lines.map { it.text })
        case.lines.zip(was.lines).forEach { (e, a) ->
            same("size of ${e.text}", e.size, a.size)
            near("x of ${e.text}", e.x, a.x)
            near("baseline of ${e.text}", e.baseline, a.baseline)
            near("capsTop of ${e.text}", e.capsTop, a.capsTop)
        }
    }.lines

    internal companion object {
        private val HOW = mapOf(
            "native" to NameLayout.How.NATIVE,
            "wrapped" to NameLayout.How.WRAPPED,
            "short" to NameLayout.How.SHORT,
            "smaller" to NameLayout.How.SMALLER,
            "short, smaller" to NameLayout.How.SHORT_SMALLER,
        )

        private val MODES = mapOf(
            "wrap" to NameMode.WRAP,
            "shorten" to NameMode.SHORTEN,
            "best_fit" to NameMode.BEST_FIT,
        )

        /** The header options a line of `names.jsonl.gz` was recorded with. */
        fun NameCase.options() = HeaderOptions(
            mode = MODES.getValue(mode),
            pairGap = SecondaryRules.CURRENT.iconPairGap,
            topLine = topLine,
            noOverflow = noOverflow,
        )
    }
}

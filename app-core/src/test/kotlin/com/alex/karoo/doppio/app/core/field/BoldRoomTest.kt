package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.layout.RunBold
import com.alex.karoo.doppio.app.core.field.layout.ValueRun
import com.alex.karoo.doppio.app.core.field.layout.valueRoom
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A bold value keeps its outlined ink in its room, over [FakeMetrics], in every cell, at every
 * step of Bold main value and Bold second value:
 *
 * - A main alone reaches no further left than its ink may without bold: the ink of its text
 *   with its advance box at the left edge of the cell's value room. So in Baseline's single and
 *   in the safe plan, Per field and Same for all, and in Header, whose main is never larger
 *   than it is alone. Where the room is all the main has, it gives way.
 * - The gear ladder's room ends its clear before the value left of it, and half that value's
 *   outline further left.
 * - The wind dial ends its clear before the outlined ink.
 */
class BoldRoomTest {
    @Test
    fun aLoneMainKeepsItsOutlinedInkInTheRoom() {
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        val gaveWay = HashSet<String>()
        var cases = 0
        for (m in CellTableGen.all) {
            val engine = FieldFixtures.engine(FakeMetrics)
            val cell = engine.cell(m.key)
            val roomLeft = cell.valueRight - cell.valueRoom
            for ((styleName, style) in STYLES) for (text in TEXTS) {
                val header = style.layout == Layout.HEADER
                val content = values(MainText.Text(text, live = true), if (header) SECOND else null)
                fun spec(step: Int) =
                    FieldSpec(cell, content, style.copy(mainBold = step), FieldEnv(false))
                fun plans(step: Int) = listOf(
                    "$styleName plan" to engine.plan(spec(step)),
                    "$styleName safe" to engine.safePlan(spec(step)),
                )
                val off = plans(0).toMap()
                for (step in 0..BoldStroke.MAX) for ((kind, plan) in plans(step)) {
                    val size = plan.fit.main
                    val run = ValueRun.run(text, size, Anchor.RIGHT, 0.0, 0.0, le, RunBold.OFF)
                    val least = roomLeft + (run.inkLeft - run.left)
                    val ink = inkLeft(plan, ColourRole.Text)
                    val at = "${m.key} $kind $text +$step: main $size"
                    assertTrue("$at: ink at $ink, left of $least", ink >= least - EXACT)
                    if (size < off.getValue(kind).fit.main) gaveWay += kind
                    cases++
                }
            }
        }
        assertTrue("$cases", cases > 0)
        val all = STYLES.flatMap { (name, _) -> listOf("$name plan", "$name safe") }.toSet()
        assertTrue("no size gave way in ${all - gaveWay}", gaveWay == all)
    }

    /**
     * Beside a second value, beside the "--" of a held one, and beside a main alone: a second
     * value without room keeps the field a pair, so the ladder is drawn, but has no number.
     */
    @Test
    fun theLaddersRoomEndsItsClearBeforeTheOutlinedValue() {
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        var cases = 0
        var reachedSecond = 0
        var reachedMain = 0
        for (m in CellTableGen.all) {
            val engine = FieldFixtures.engine(FakeMetrics)
            val cell = engine.cell(m.key)
            for ((_, style) in BASELINE) for (content in LADDERS) for ((main, second) in BOLDS) {
                val bold = style.copy(mainBold = main, secondBold = second)
                val env = FieldEnv(false, extra = LADDER)
                val plan = engine.plan(FieldSpec(cell, content, bold, env))
                val bars = plan.ops.filterIsInstance<DrawOp.Box>().filter {
                    it.role == ColourRole.DialTrack || it.role == ColourRole.MainIcon
                }
                if (bars.size < 2) continue
                val roomEnd = bars[0].l + bars.size * (bars[1].l - bars[0].l)
                // The value left of the ladder: the second value where it is drawn.
                val fit = plan.fit
                val left = if (fit.second > 0) ColourRole.Secondary else ColourRole.Text
                val text = if (fit.second > 0) checkNotNull(fit.secondText) else MAIN_TEXT
                val size = if (fit.second > 0) fit.second else fit.main
                val compact = fit.second > 0
                val run = ValueRun.run(text, size, Anchor.RIGHT, 0.0, 0.0, le, RunBold.OFF, compact)
                // Where its advance box starts, half its outline further left.
                val reach = inkLeft(plan, left) - (run.inkLeft - run.left)
                val at = "${m.key} $text $main/$second"
                assertTrue("$at: room to $roomEnd", roomEnd + CLEAR <= reach + EXACT)
                val outline = plan.ops.filterIsInstance<DrawOp.Glyph>()
                    .first { it.role == left }.stroke
                if (outline > 0.0 && abs(roomEnd + CLEAR - reach) < EXACT) {
                    if (fit.second > 0) reachedSecond++ else reachedMain++
                }
                cases++
            }
        }
        assertTrue("$cases", cases > 0)
        assertTrue("no ladder's room reached an outlined second value", reachedSecond > 0)
        assertTrue("no ladder's room reached an outlined main alone", reachedMain > 0)
    }

    @Test
    fun theDialEndsItsClearBeforeTheOutlinedInk() {
        var cases = 0
        var held = 0
        for (m in CellTableGen.all) {
            val engine = FieldFixtures.engine(FakeMetrics)
            val cell = engine.cell(m.key)
            for ((_, style) in BASELINE) for ((main, second) in BOLDS) {
                val bold = style.copy(mainBold = main, secondBold = second)
                val plan = engine.plan(FieldSpec(cell, WIND, bold, FieldEnv(false, extra = DIAL)))
                val track = plan.ops.filterIsInstance<DrawOp.Arc>()
                    .firstOrNull { it.role == ColourRole.DialTrack } ?: continue
                val right = track.cx + track.r + track.width / 2
                val left = if (plan.fit.second > 0) ColourRole.Secondary else ColourRole.Text
                val ink = inkLeft(plan, left)
                val at = "${m.key} $main/$second"
                assertTrue("$at: dial to $right, ink at $ink", right + DIAL_CLEAR <= ink + EXACT)
                if (main + second > 0 && abs(right + DIAL_CLEAR - ink) < EXACT) held++
                cases++
            }
        }
        assertTrue("$cases", cases > 0)
        assertTrue("no dial reached an outlined value", held > 0)
    }

    /**
     * Where the ink of [plan]'s value in [role] starts, its outline included, over
     * [FakeMetrics]: its glyphs' and its rectangles'.
     */
    private fun inkLeft(plan: FieldPlan, role: ColourRole): Double {
        val glyphs = plan.ops.filterIsInstance<DrawOp.Glyph>().filter { it.role == role }.map {
            it.x - FakeMetrics.text(it.face, it.size, "${it.ch}").inkLeft - it.stroke / 2
        }
        val boxes = plan.ops.filterIsInstance<DrawOp.Box>().filter { it.role == role }.map { it.l }
        return (glyphs + boxes).min()
    }

    private companion object {
        const val EXACT = 1e-9

        /** The gear ladder's clear from the values, and the dial's from their ink, in px. */
        const val CLEAR = 8
        const val DIAL_CLEAR = 8

        /** Mains as long as a field shows, and one the room never holds back. */
        val TEXTS = listOf("1:23:45", "12345", "88:88", "27.8")

        val BOLDS = listOf(0 to 0, 1 to 0, 0 to 3, 3 to 0, 3 to 3)

        val BASELINE = listOf(
            "baseline" to baselineStyle,
            "same" to baselineStyle.copy(mainSize = MainSize.SAME),
        )
        val STYLES = BASELINE +
            ("header" to baselineStyle.copy(layout = Layout.HEADER))

        val SECOND = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)

        fun values(main: MainText, second: Second?) = FieldContent.Values(
            name = FieldName("LAP AVG SPEED", listOf("LAP SPEED")),
            icons = listOf(IconIds.SPEED),
            main = main,
            second = second,
        )

        const val MAIN_TEXT = "2.94"
        val LADDER = FieldExtra.GearLadder(cogs = 12, current = 6, mainPx = 60)
        val LADDERS = listOf(
            values(MainText.Text(MAIN_TEXT, live = true), Second.Text("17", null, live = true)),
            values(
                MainText.Text(MAIN_TEXT, live = true),
                Second.Held(Second.Text("17", null, live = true)),
            ),
            values(
                MainText.Text(MAIN_TEXT, live = true),
                Second.Text("8".repeat(30), null, live = true),
            ),
        )

        val DIAL = FieldExtra.WindDial(200.0)
        val WIND = FieldContent.Values(
            name = FieldName("WIND", emptyList()),
            icons = listOf(IconIds.WIND),
            main = MainText.Text("18.5", live = true),
            second = Second.Text("-12.5", IconIds.WIND, live = true),
        )
    }
}

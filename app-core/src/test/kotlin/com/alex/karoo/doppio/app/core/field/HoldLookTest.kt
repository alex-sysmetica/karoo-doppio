package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A second value without a number in Baseline, missing or held in a blip: "--" and its icon stand
 * where the number and its icon do, and nothing else moves (KE-120). It needs no fixture.
 */
class HoldLookTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val text = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)
    private val zone = Second.Zone(3, 5, ZoneKind.HR, "ZONE", IconIds.HR_HEART, live = true)

    private fun specs(second: Second?): List<FieldSpec> =
        listOf("238x126", "478x200").flatMap { key ->
            MainSize.entries.flatMap { size ->
                IconOrder.entries.flatMap { order ->
                    listOf(MainText.Text("28.4", live = true), MainText.Dashes).map { main ->
                        FieldSpec(
                            cell = engine.cell(key),
                            content = FieldContent.Values(
                                name = FieldName("LAP AVG SPEED", listOf("LAP SPEED")),
                                icons = listOf(IconIds.SPEED),
                                main = main,
                                second = second,
                                nameProbe = NameProbe("27.8", "21.5"),
                            ),
                            style = baselineStyle.copy(mainSize = size, iconOrder = order),
                            env = FieldEnv(cardsOff = false),
                        )
                    }
                }
            }
        }

    private fun plans(second: Second?): List<FieldPlan> = specs(second).map(engine::plan)

    private fun icons(plan: FieldPlan): List<DrawOp.Icon> =
        plan.ops.filterIsInstance<DrawOp.Icon>()

    private fun ofSecond(op: DrawOp): Boolean = when (op) {
        is DrawOp.Glyph -> op.role == ColourRole.Secondary
        is DrawOp.Box -> op.role != ColourRole.Text
        is DrawOp.Line -> op.face == Face.CHIP
        is DrawOp.Icon -> op.role != ColourRole.MainIcon
        else -> true
    }

    /** The test would prove nothing if the same pair had no room for its second value. */
    @Test
    fun thePairShowsALiveSecond() {
        for (second in listOf(text, zone)) {
            for (plan in plans(second)) {
                assertTrue("$plan", plan.fit.second > 0 && plan.ops.any(::ofSecond))
                assertEquals(2, icons(plan).size)
            }
        }
    }

    /** The plan of the live pair, but for the second value's glyphs: "--" at their size. */
    private fun assertDashes(live: List<FieldPlan>, without: List<FieldPlan>) {
        assertEquals(live.size, without.size)
        live.zip(without).forEach { (number, dashes) ->
            fun rest(plan: FieldPlan) = plan.ops.filterNot { it !is DrawOp.Icon && ofSecond(it) }
            assertEquals(rest(number), rest(dashes))
            val drawn = dashes.ops.filter { it !is DrawOp.Icon && ofSecond(it) }
            assertEquals("--", drawn.map { (it as DrawOp.Glyph).ch }.joinToString(""))
            assertTrue(drawn.all { (it as DrawOp.Glyph).role == ColourRole.Secondary })
            assertEquals(number.fit.copy(secondText = "--"), dashes.fit)
            // "--" ends where the number does, left of the main.
            val main = dashes.ops.filterIsInstance<DrawOp.Glyph>()
                .filter { it.role == ColourRole.Text }.minOf { it.x }
            assertTrue(drawn.all { (it as DrawOp.Glyph).x < main })
        }
    }

    /**
     * Before the first number: fitted as the value's sample, or as the chip a zone will have, so
     * its number moves nothing. A chip is wider than "--": some main is smaller for it (KE-155).
     */
    @Test
    fun aMissingSecondIsDashesInTheRoomOfItsNumber() {
        assertDashes(plans(text), plans(Second.Missing(text.icon)))
        val live = plans(zone)
        assertDashes(live, plans(Second.Missing(zone.icon, zone = true, chip = zone.copy(n = 1))))
        val narrow = plans(text.copy(text = "--"))
        assertTrue(live.zip(narrow).any { (number, dashes) -> number.fit.main < dashes.fit.main })
    }

    /** A blip keeps the fit of the last number, a chip's too, where the "--" has no chip. */
    @Test
    fun aHeldSecondIsDashesInTheRoomOfItsLastNumber() {
        assertDashes(plans(text), plans(Second.Held(text)))
        assertDashes(plans(zone), plans(Second.Held(zone)))
    }

    /** A number with a letter after it, as a rate has, is a number all the same. */
    @Test
    fun aMissingNumberWithALetterIsDashesInTheRoomOfItsSample() {
        fun rates(second: Second) = specs(second).map { spec ->
            val values = spec.content as FieldContent.Values
            engine.plan(spec.copy(content = values.copy(nameProbe = NameProbe("64", "12:34h"))))
        }
        val live = rates(text.copy(text = "12:34h"))
        assertDashes(live, rates(Second.Missing(text.icon)))
        // The number is wide enough to make some main smaller than "--" would.
        val narrow = rates(text.copy(text = "--"))
        assertTrue(live.zip(narrow).any { (number, dashes) -> number.fit.main < dashes.fit.main })
    }

    /**
     * "--" can be wider than the number the pair was fitted with: than a sample of one digit, or
     * one that lost its decimals. It then gets smaller until its ink starts no further left than
     * the first icon's, where a number may start too; the main, the name and the icons stay as
     * the number has them (KE-155).
     */
    @Test
    fun dashesWiderThanTheirNumberStayInsideTheCell() {
        var smaller = 0
        for (row in CellTableGen.all) for (step in -3..3) for (bold in listOf(0, BoldStroke.MAX)) {
            val style = baselineStyle.copy(secondarySize = step, secondBold = bold)
            for (main in listOf("184.4", "20:48", "-1048")) for (sample in listOf("6", "2.4")) {
                fun plan(second: Second) = engine.plan(
                    FieldSpec(
                        cell = engine.cell(row.key),
                        content = FieldContent.Values(
                            name = FieldName("SPEED", emptyList()),
                            icons = listOf(IconIds.SPEED),
                            main = MainText.Text(main, live = true),
                            second = second,
                            nameProbe = NameProbe(main, sample),
                        ),
                        style = style,
                        env = FieldEnv(cardsOff = false),
                    ),
                )
                val live = Second.Text(sample, text.icon, live = true)
                val number = plan(live)
                if (number.fit.second == 0) continue
                for (without in listOf(Second.Missing(text.icon), Second.Held(live))) {
                    val dashes = plan(without)
                    val where = "${row.key}, $step, bold $bold: $main and $sample as $without"
                    fun rest(plan: FieldPlan) =
                        plan.ops.filterNot { it !is DrawOp.Icon && ofSecond(it) }
                    assertEquals(where, rest(number), rest(dashes))
                    assertEquals(where, number.fit.main, dashes.fit.main)
                    val drawn = dashes.ops.filterIsInstance<DrawOp.Glyph>()
                        .filter { it.role == ColourRole.Secondary }
                    assertEquals(where, "--", drawn.map { it.ch }.joinToString(""))
                    assertEquals(where, dashes.fit.second.toDouble(), drawn[0].size, 0.0)
                    val size = dashes.fit.second
                    val end = drawn[0].x + (REACH + ADVANCE) * size
                    val left = dashesLeft(end, size, bold)
                    assertEquals(where, drawn[0].x - drawn[0].stroke / 2, left, Diff.PX)
                    assertTrue("$where: the ink starts at $left", left >= row.rightInset)
                    // As large as the room lets it be, and never larger than its number.
                    assertTrue(where, size <= number.fit.second)
                    if (size < number.fit.second) {
                        smaller++
                        assertTrue(where, dashesLeft(end, size + 1, bold) < row.rightInset)
                    }
                }
            }
        }
        assertTrue("no \"--\" is wider than its room", smaller > 0)
    }

    /** Where the ink of a "--" of [size] px starts whose advance box ends at [end]. */
    private fun dashesLeft(end: Double, size: Int, bold: Int): Double =
        end - (ADVANCE + REACH) * size - BoldStroke.stroke(bold, size) / 2

    /** A sample that starts with a letter, a zone's word without its chip, is fitted on "--". */
    @Test
    fun aMissingSecondWhoseSampleIsNoNumberIsFittedAsDashes() {
        for (probe in listOf(NameProbe("27.8", "ZONE 3"), NameProbe("27.8", null), null)) {
            for (spec in specs(Second.Missing(IconIds.HR_HEART))) {
                val values = spec.content as FieldContent.Values
                val plan = engine.plan(spec.copy(content = values.copy(nameProbe = probe)))
                assertEquals("--", plan.fit.secondText)
                assertEquals(2, icons(plan).size)
            }
        }
    }

    /** Both icons and the name keep the colours of a pair, where a single's have their own. */
    @Test
    fun thePairDoesNotTurnIntoASingle() {
        for (plan in plans(Second.Missing(text.icon)) + plans(Second.Held(text))) {
            val roles = icons(plan).map { it.role }
            assertEquals(setOf(ColourRole.MainIcon, ColourRole.Secondary), roles.toSet())
            assertEquals(2, roles.size)
        }
        for (plan in plans(second = null)) {
            assertEquals(listOf(ColourRole.SingleIcon), icons(plan).map { it.role })
        }
    }

    private companion object {
        /** The advance of "--" in em, and how far its ink of the fake font reaches out of it. */
        const val ADVANCE = 0.92
        const val REACH = 0.02
    }
}

/**
 * The style as the app stores it, in Baseline with each field's own main size, the second value
 * at Default: half the main.
 */
internal val baselineStyle = FieldStyle(
    layout = Layout.BASELINE,
    iconOrder = IconOrder.MAIN_FIRST,
    secondarySize = 0,
    line = Line.BELOW,
    longNames = LongNames.SHORTEN,
    mainSize = MainSize.PER_FIELD,
    zoneMeter = true,
    dataIcons = true,
    lapAvgBar = false,
)

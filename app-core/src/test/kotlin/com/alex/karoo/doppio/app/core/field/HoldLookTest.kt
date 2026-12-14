package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A second value without a number in Baseline, missing or held in a blip: "--" and its icon stand
 * where the number and its icon do, and nothing else moves (owner, 2026-12-14, KE-120). It needs
 * no fixture.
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

    /** Before the first number: fitted as the value's sample, so its number moves nothing. */
    @Test
    fun aMissingSecondIsDashesInTheRoomOfItsSample() =
        assertDashes(plans(text), plans(Second.Missing(text.icon)))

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

    /** A sample that starts with a letter, as a zone's word, is none: it is fitted on "--". */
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
    markPlace = MarkPlace.PER_CATEGORY,
    lapAvgBar = false,
)

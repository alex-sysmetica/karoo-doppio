package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A blip of a live reading in Baseline: a held second value goes with its icon, as a missing one
 * does. The main takes its room, and the pair does not turn into a single. It needs no fixture.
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

    @Test
    fun aHeldSecondIsDroppedWithItsIconAsAMissingOne() {
        val missing = plans(Second.Missing(IconIds.HR_HEART))
        assertEquals(missing, plans(Second.Held(text)))
        assertEquals(missing, plans(Second.Held(zone)))
        for (plan in missing) {
            assertEquals(emptyList<DrawOp>(), plan.ops.filter(::ofSecond))
            assertEquals(0, plan.fit.second)
            assertEquals(null, plan.fit.secondText)
            assertEquals(null, plan.fit.secondBaseline)
            assertEquals(0, plan.fit.step)
        }
    }

    /** The main icon and the name keep the colours of a pair, where a single's have their own. */
    @Test
    fun thePairDoesNotTurnIntoASingle() {
        val held = plans(Second.Held(text))
        val single = plans(second = null)
        held.zip(single).forEach { (pair, alone) ->
            assertEquals(listOf(ColourRole.MainIcon), icons(pair).map { it.role })
            assertEquals(listOf(ColourRole.SingleIcon), icons(alone).map { it.role })
            val recoloured = alone.ops.map {
                when {
                    it is DrawOp.Icon -> it.copy(role = ColourRole.MainIcon)
                    it is DrawOp.Line && it.face == Face.LABEL -> it.copy(role = ColourRole.Name)
                    else -> it
                }
            }
            assertEquals(recoloured, pair.ops)
            assertEquals(alone.fit, pair.fit)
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
    side = Side.LEFT,
    line = Line.BELOW,
    longNames = LongNames.SHORTEN,
    mainSize = MainSize.PER_FIELD,
    zoneMeter = true,
    dataIcons = true,
    markPlace = MarkPlace.PER_CATEGORY,
    lapAvgBar = false,
)

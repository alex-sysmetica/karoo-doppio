package com.alex.karoo.doppio.app.core.field

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two icons side by side keep [SecondaryRules.iconPairGap] between their boxes, 3 px for all:
 * Baseline's main and second icon, and a value's two icons in either layout. Every recorded plan
 * of `plans.jsonl.gz` is planned under the rider's rules, over [FakeMetrics].
 */
class IconPairGapTest {
    @Test
    fun twoIconsInARowKeepThePairGapBetweenTheirBoxes() {
        var counted = 0
        val wrong = mutableListOf<String>()
        FieldFixtures.read(FieldFixtures.PLANS) { gz ->
            val engine = FieldFixtures.engine(FakeMetrics)
            FixtureLoader.plans(gz).filter { it.chip == null }.forEach { line ->
                val case = line.case
                val rules = SecondaryRules.CURRENT
                val spec = FieldSpec(
                    engine.cell(case.cellKey),
                    case.content,
                    case.style.copy(secondaryRules = rules),
                    case.env,
                )
                val icons = engine.plan(spec).ops.filterIsInstance<DrawOp.Icon>()
                icons.zipWithNext()
                    // One row: the boxes overlap up and down (each icon may sit by its shape).
                    .filter { (a, b) -> abs(a.y - b.y) < a.box / 2 && b.x > a.x }
                    .forEach { (a, b) ->
                        counted++
                        val gap = b.x - (a.x + a.box)
                        if (abs(gap - rules.iconPairGap) > EPS) {
                            wrong += "${case.id} ${a.id.value} ${b.id.value} gap $gap"
                        }
                    }
            }
        }
        assertTrue("no recorded pair of icons in a row", counted > 0)
        assertEquals("icon pairs off the gap", emptyList<String>(), wrong.take(PRINTED))
    }

    @Test
    fun theRiderHasThreePx() = assertEquals(3.0, SecondaryRules.CURRENT.iconPairGap, 0.0)

    private companion object {
        const val EPS = 1e-6
        const val PRINTED = 20
    }
}

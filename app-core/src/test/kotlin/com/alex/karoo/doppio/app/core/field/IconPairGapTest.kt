package com.alex.karoo.doppio.app.core.field

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two icons side by side keep [SecondaryRules.iconPairGap] between their boxes (owner,
 * 2026-12-07, on Baseline's two icons: "+2 px for all"): Baseline's main and second icon, and a
 * value's two icons in either layout. Every recorded plan of `plans.jsonl.gz` is planned under
 * the rider's rules and under [RecordedRules], whose boxes touch as the mock's do, over
 * [FakeMetrics].
 */
class IconPairGapTest {
    @Test
    fun twoIconsInARowKeepThePairGapBetweenTheirBoxes() {
        val counted = mutableMapOf<SecondaryRules, Int>()
        val wrong = mutableListOf<String>()
        FieldFixtures.read(FieldFixtures.PLANS) { gz ->
            val engine = FieldFixtures.engine(FakeMetrics)
            FixtureLoader.plans(gz).filter { it.chip == null }.forEach { line ->
                val case = line.case
                for (rules in listOf(SecondaryRules.CURRENT, RecordedRules)) {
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
                            counted.merge(rules, 1, Int::plus)
                            val gap = b.x - (a.x + a.box)
                            if (abs(gap - rules.iconPairGap) > EPS) {
                                wrong += "${case.id} ${a.id.value} ${b.id.value} gap $gap"
                            }
                        }
                }
            }
        }
        val current = counted[SecondaryRules.CURRENT] ?: 0
        val recorded = counted[RecordedRules] ?: 0
        assertTrue("no recorded pair of icons in a row", recorded > 0)
        // The rider's smaller Baseline room (a tenth of the main, 8 px at least; KE-105) keeps a
        // second value, and its icon, in a few cards-off cells where the mock's room drops it.
        assertTrue("$current pairs under the rider's rules, $recorded recorded", current >= recorded)
        assertEquals("icon pairs off the gap", emptyList<String>(), wrong.take(PRINTED))
    }

    @Test
    fun theRiderHasTwoPxAndTheRecordedRulesNone() {
        assertEquals(2.0, SecondaryRules.CURRENT.iconPairGap, 0.0)
        assertEquals(0.0, RecordedRules.iconPairGap, 0.0)
    }

    private companion object {
        const val EPS = 1e-6
        const val PRINTED = 20
    }
}

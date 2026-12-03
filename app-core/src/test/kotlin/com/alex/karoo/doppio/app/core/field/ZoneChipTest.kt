package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.ChipGeometry
import org.junit.Assert.assertEquals
import org.junit.Test

/** A zone chip alone. How it is drawn, in a field and alone, is in [PlanParityTest]. */
class ZoneChipTest {
    private val zone = Second.Zone(3, 5, ZoneKind.HR, "ZONE", icon = null, live = true)

    /** The plan says what it holds, as a field's does, and it has room for the whole chip. */
    @Test
    fun aChipAloneNamesItsTextAndItsSize() {
        val engine = FieldFixtures.engine(FakeMetrics)
        for (meter in listOf(true, false)) {
            val plan = engine.zoneChip(zone, sizePx = 25, meter = meter)
            val chip = ChipGeometry.of(zone, 25, meter, FieldFixtures.layoutEnv(FakeMetrics))
            assertEquals("ZONE 3", plan.fit.secondText)
            assertEquals(25, plan.fit.second)
            assertEquals(0, plan.fit.main)
            assertEquals(chip.h, plan.fit.secondBaseline!!, 0.0)
            val rim = plan.ops.first() as DrawOp.Box
            assertEquals(listOf(0.0, 0.0, chip.w, chip.h), listOf(rim.l, rim.t, rim.r, rim.b))
            assertEquals(0.0, plan.w - chip.w, 1.0)
            assertEquals(true, plan.w >= chip.w && plan.h >= chip.h)
        }
    }
}

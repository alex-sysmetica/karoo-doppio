package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The colours of every recorded display list: the role of each op, resolved by the palette of its
 * line, has the recorded hex, in the light and in the dark theme. The plans themselves are
 * compared in [PlanParityTest], roles included, so every plan draws in these colours.
 */
class PlanHexTest {
    @Test
    fun everyRecordedOpHasItsColour() = FieldFixtures.read(FieldFixtures.PLANS) { gz ->
        val ops = sortedMapOf<Theme, Int>()
        val plans = sortedMapOf<Theme, Int>()
        val palettes = mutableSetOf<PaletteSpec>()
        val roles = mutableSetOf<String>()
        val failed = mutableListOf<String>()
        FixtureLoader.plans(gz).forEach { plan ->
            val spec = plan.case.palette
            val palette = FieldPalette.of(spec, ColourTableGen, FieldTokensGen)
            assertEquals("${plan.case.id}: a hex per op", plan.ops.size, plan.hex.size)
            plan.ops.zip(plan.hex).forEachIndexed { i, (op, hex) ->
                val role = roleOf(op)
                val actual = hexOf(palette.fill(role))
                if (actual != hex) {
                    failed += "${plan.case.id} ${spec.theme} ops[$i] $role: " +
                        "expected $hex, was $actual"
                }
                roles += role::class.java.simpleName
            }
            palettes += spec
            plans.merge(spec.theme, 1, Int::plus)
            ops.merge(spec.theme, plan.ops.size, Int::plus)
        }
        println("PlanHexTest: plans $plans, ops $ops, ${palettes.size} palettes, roles $roles")
        assertEquals(failed.take(12).joinToString("\n  ", "\n  "), 0, failed.size)

        // What the recording must hold for this test to say something.
        assertEquals(Theme.entries.toSet(), plans.keys)
        assertEquals(1, plans.values.distinct().size)
        assertEquals(ALL_ROLES, roles)
        assertEquals(Highlight.entries.toSet(), palettes.map { it.highlight }.toSet())
        assertEquals(ZoneColours.entries.toSet(), palettes.map { it.zoneColours }.toSet())
        val offered = ColourTableGen.rows.filter { it.offered }.map { it.id }.toSet()
        assertTrue(palettes.map { it.colour }.toSet().containsAll(offered))
    }

    private fun roleOf(op: DrawOp): ColourRole = when (op) {
        is DrawOp.Glyph -> op.role
        is DrawOp.Line -> op.role
        is DrawOp.Box -> op.role
        is DrawOp.Poly -> op.role
        is DrawOp.Icon -> op.role
        is DrawOp.Arc -> op.role
        is DrawOp.Stroke -> op.role
    }

    private companion object {
        /** Every role but the idle icon, which no state of the app draws. */
        val ALL_ROLES = setOf(
            "Text", "Name", "MainIcon", "SingleIcon", "Secondary", "Cell", "DialTrack", "UnsetInk",
            "ZoneFill", "ZoneRim", "ZoneInk", "ZoneRest", "ZoneEdge", "ZoneOff", "ZoneAverage",
        )
    }
}

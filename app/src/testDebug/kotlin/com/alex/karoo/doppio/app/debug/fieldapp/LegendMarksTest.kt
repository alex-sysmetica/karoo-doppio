package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.HeaderIconIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.MarkKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LegendMarksTest {
    private fun marked(set: IconSet): List<IconId> =
        IconFamilies.icons(set).filter { LegendMarks.kinds(it).isNotEmpty() }

    @Test
    fun theIconsWithMarksAreTheOnesEachStyleHasATwinOf() {
        for (set in IconSet.entries) for (icon in IconFamilies.icons(set)) {
            val twin = HeaderIconsGen.of(icon) != null
            assertEquals(icon.value, twin, LegendMarks.kinds(icon).isNotEmpty())
            assertEquals(icon.value, twin, BaselineIconsGen.of(icon) != null)
        }
        assertEquals(48, marked(IconSet.HEADER).size)
    }

    /** Reading a path fails unless it holds the marks its icon is known to carry. */
    @Test
    fun everyDrawingHoldsItsMarksAndItsInk() {
        for (set in IconSet.entries) for (icon in IconFamilies.icons(set)) {
            val what = "${set.label}: ${icon.value}"
            val anatomy = LegendMarks.anatomy(set, icon)
            assertEquals(what, LegendMarks.kinds(icon), anatomy.marks.map { it.kind })
            val ink = when (set) {
                IconSet.HEADER -> HeaderIconsGen.of(icon)?.ink
                IconSet.BASELINE -> BaselineIconsGen.of(icon)?.ink
            } ?: continue
            assertEquals(what, ink.top, anatomy.ink.t, INK)
            assertEquals(what, ink.bottom, anatomy.ink.b, INK)
        }
    }

    /** An arrow ends in one point: at its top for a maximum, at its bottom for a minimum. */
    @Test
    fun everyArrowPointsTheWayItsNameSays() {
        var arrows = 0
        for (set in IconSet.entries) for (icon in marked(set)) {
            for (mark in LegendMarks.anatomy(set, icon).marks) {
                val tip = when (mark.kind) {
                    MarkKind.UP -> mark.box.t
                    MarkKind.DOWN -> mark.box.b
                    else -> continue
                }
                val ends = Regex("(-?[0-9.]+),(-?[0-9.]+)").findAll(mark.d)
                    .filter { it.groupValues[2].toDouble() == tip }.map { it.groupValues[1] }
                assertEquals("${set.label}: ${icon.value}", 1, ends.toSet().size)
                arrows++
            }
        }
        assertEquals(32, arrows)
    }

    /** Every mark stands on the line its kind shares, but for the few with a line of their own. */
    @Test
    fun noMarkIsOffItsLine() {
        for (set in IconSet.entries) {
            val own = mutableSetOf<IconId>()
            for (icon in marked(set)) {
                val lines = LegendMarks.lines(set, icon, LegendMarks.anatomy(set, icon).marks)
                val off = lines.filter { it.fit == LineFit.OFF }
                assertTrue("${set.label}: ${icon.value}: $off", off.isEmpty())
                if (lines.any { it.fit == LineFit.OWN }) own += icon
            }
            val expected = when (set) {
                IconSet.HEADER -> setOf(IconIds.NV_TSR_ARR_TR, IconIds.NV_TSUN_ARR_TR)
                IconSet.BASELINE -> setOf(IconIds.LS_BADGE_DISTANCE, IconIds.LS_LAST_DISTANCE)
            }
            assertEquals(set.label, expected, own)
        }
    }

    /** In Header a family's legends start on one line, so its icons line up under each other. */
    @Test
    fun aFamilysLegendsStartOnOneLineInHeader() {
        val families = listOf(
            IconFamily.SPEED, IconFamily.HEART_RATE, IconFamily.CADENCE, IconFamily.ELEVATION,
        )
        for (family in families) {
            val lefts = family.ids(IconSet.HEADER)
                .flatMap { LegendMarks.anatomy(IconSet.HEADER, it).marks }.map { it.box.l }
            assertTrue(
                "${family.title}: ${lefts.distinct()}",
                lefts.max() - lefts.min() <= LegendMarks.TOLERANCE,
            )
        }
    }

    @Test
    fun theStripShowsEachMarkOnce() {
        fun strip(set: IconSet) = LegendMarks.groups(set).map { "${it.label} ${it.icons}" }
        assertEquals(
            listOf(
                "Average 4", "Lap average 5", "Max, to sunrise 10", "Min, to sunset 6",
                "Last lap 9", "Lap 29", "Lap distance 2", "Target 2", "Lap number 1",
            ),
            strip(IconSet.BASELINE),
        )
        assertEquals(
            listOf(
                "Average 4", "Lap average 5", "Max 9", "To sunrise 1", "Min 5", "To sunset 1",
                "Last lap 9", "Lap 31", "Target 2", "Lap number 1",
            ),
            strip(IconSet.HEADER),
        )
        for (set in IconSet.entries) for (group in LegendMarks.groups(set)) {
            val level = group.lines.filter { it.edge in listOf(UnitEdge.TOP, UnitEdge.BOTTOM) }
            assertEquals("${set.label}: ${group.label}", 1, level.size)
        }
    }

    /** The legends keep at least 3.06 units from a shape to a lap badge, 2.51 to another mark. */
    @Test
    fun noMarkComesCloserToItsShapeThanTheLegendsAllow() {
        val least = IconSet.entries.flatMap { set -> marked(set).map { set to it } }
            .flatMap { (set, icon) ->
                val anatomy = LegendMarks.anatomy(set, icon)
                anatomy.marks.zip(anatomy.gaps) { mark, gap -> mark.kind to gap.units }
            }
            .groupBy({ it.first == MarkKind.BADGE }, { it.second }).mapValues { it.value.min() }
        assertEquals(3.06, least.getValue(true), 0.01)
        assertEquals(2.51, least.getValue(false), 0.01)
    }

    @Test
    fun thePlainIconsAndTheZoneHeartAreAllShape() {
        for (icon in listOf(IconIds.SPEED, IconIds.DP_GLYPH, HeaderIconIds.ZONE_HEART)) {
            val anatomy = LegendMarks.anatomy(IconSet.HEADER, icon)
            assertEquals(anatomy.ink, anatomy.shape)
            assertTrue(anatomy.gaps.isEmpty())
        }
    }

    private companion object {
        /** The tables' ink is measured on a grid of 1/12 unit. */
        const val INK = 0.1
    }
}

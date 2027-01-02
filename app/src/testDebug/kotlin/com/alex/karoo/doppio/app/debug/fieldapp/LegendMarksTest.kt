package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.field.LegendInk
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.MarkKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LegendMarksTest {
    private val marked: List<IconId> =
        IconFamilies.icons.filter { LegendMarks.kinds(it).isNotEmpty() }

    @Test
    fun theIconsWithMarksAreTheOnesEachStyleHasATwinOf() {
        for (icon in IconFamilies.icons) {
            val zone = IconFamily.ZONES[icon]
            val header = zone?.let(HeaderIconsGen::zone) ?: HeaderIconsGen.of(icon)
            val baseline = zone?.let(BaselineIconsGen::zone) ?: BaselineIconsGen.of(icon)
            assertEquals(icon.value, header != null, LegendMarks.kinds(icon).isNotEmpty())
            assertEquals(icon.value, header != null, baseline != null)
        }
        assertEquals(62 + 2, marked.size)
    }

    /** Reading a path fails unless it holds the marks its icon is known to carry. */
    @Test
    fun everyDrawingHoldsItsMarksAndItsInk() {
        val ink = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen)
        for (set in IconSet.entries) for (icon in IconFamilies.icons) {
            val what = "${set.label}: ${icon.value}"
            val anatomy = LegendMarks.anatomy(set, icon)
            assertEquals(what, LegendMarks.kinds(icon), anatomy.marks.map { it.kind })
            val row = checkNotNull(ink.of(set.drawing(icon))) { what }
            assertEquals(what, row.top, anatomy.ink.t, INK)
            assertEquals(what, row.bottom, anatomy.ink.b, INK)
        }
    }

    /** An arrow ends in one point: at its top for a maximum, at its bottom for a minimum. */
    @Test
    fun everyArrowPointsTheWayItsNameSays() {
        var arrows = 0
        for (set in IconSet.entries) for (icon in marked) {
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
        assertEquals(44, arrows)
    }

    /** Every mark stands on the line its kind shares, but for the few with a line of their own. */
    @Test
    fun noMarkIsOffItsLine() {
        for (set in IconSet.entries) {
            val own = mutableSetOf<IconId>()
            for (icon in marked) {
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
            // A zone's bars stand closer: they follow the shape where it narrows.
            val lefts = (family.icons - IconFamily.ZONES.keys)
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
                "Average 7", "Lap average, climb average 8", "Max, to sunrise 15",
                "Min, to sunset 7", "Last lap 9", "Lap 35", "Lap distance 2", "Climb 1", "Target 2",
                "Lap number 1", "Zone 2",
            ),
            strip(IconSet.BASELINE),
        )
        assertEquals(
            listOf(
                "Average 7", "Lap average, climb average 8", "Max 14", "To sunrise 1", "Min 6",
                "To sunset 1", "Last lap 9", "Lap 37", "Climb 1", "Target 2", "Lap number 1",
                "Zone 2",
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
        val least = IconSet.entries.flatMap { set -> marked.map { set to it } }
            .flatMap { (set, icon) ->
                val anatomy = LegendMarks.anatomy(set, icon)
                anatomy.marks.zip(anatomy.gaps) { mark, gap -> mark.kind to gap.units }
            }
            .groupBy({ it.first == MarkKind.BADGE }, { it.second }).mapValues { it.value.min() }
        assertEquals(3.06, least.getValue(true), 0.01)
        assertEquals(2.51, least.getValue(false), 0.01)
    }

    @Test
    fun thePlainIconsAreAllShape() {
        for (icon in listOf(IconIds.SPEED, IconIds.DP_GLYPH)) {
            val anatomy = LegendMarks.anatomy(IconSet.HEADER, icon)
            assertEquals(anatomy.ink, anatomy.shape)
            assertTrue(anatomy.gaps.isEmpty())
        }
    }

    /** A zone's mark is its three bars together, beside the whole plain shape. */
    @Test
    fun aZonesMarkIsItsThreeBars() {
        for (set in IconSet.entries) for ((icon, plain) in IconFamily.ZONES) {
            val anatomy = LegendMarks.anatomy(set, icon)
            assertEquals(LegendMarks.anatomy(set, plain).shape, anatomy.shape)
            val bars = anatomy.marks.single()
            assertEquals(3, bars.d.count { it == 'Z' })
            val height = if (set == IconSet.HEADER) 10.5 else 13.0
            assertEquals("${set.label}: ${icon.value}", height, bars.box.height, 0.01)
        }
    }

    private companion object {
        /** The tables' ink is measured on a grid of 1/12 unit. */
        const val INK = 0.1
    }
}

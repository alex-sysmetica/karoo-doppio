package com.alex.karoo.doppio.app.field.gen

import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.IconAnatomy
import com.alex.karoo.doppio.app.field.MarkKind
import com.alex.karoo.doppio.app.field.ModifierKind
import com.alex.karoo.doppio.app.field.ModifierPlace
import com.alex.karoo.doppio.app.field.OverlapFamily
import com.alex.karoo.doppio.app.field.UnitBox
import com.alex.karoo.doppio.app.field.UnitPoint
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rows the part `icons` generates into the debug table IconAnatomies.kt. */
class IconAnatomyGenTest {
    /** Every constant of IconIds. A value class constant is a static String field on the JVM. */
    private val ids: List<IconId> = IconIds::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        .map { field ->
            field.isAccessible = true
            IconId(field.get(null) as String)
        }

    /** The ids with a drawing. */
    private val drawings: List<IconId> = ids.filter { IconPathsGen.of(it) != null }

    private val rows: List<Pair<IconId, IconAnatomy>> =
        drawings.map { it to requireNotNull(IconAnatomyGen.of(it)) { it.value } }

    private fun inReach(box: UnitBox) = box.l >= REACH.l && box.t >= REACH.t &&
        box.r <= REACH.r && box.b <= REACH.b && box.l < box.r && box.t < box.b

    private fun inReach(p: UnitPoint) = p.x in REACH.l..REACH.r && p.y in REACH.t..REACH.b

    /** True when [inner] lies inside [outer] grown by [slack] on every side. */
    private fun inside(inner: UnitBox, outer: UnitBox, slack: Double = 0.0) =
        inner.l >= outer.l - slack && inner.t >= outer.t - slack &&
            inner.r <= outer.r + slack && inner.b <= outer.b + slack

    @Test
    fun everyDrawingHasARowAndNothingElseHasOne() {
        assertEquals(98, drawings.size)
        for (id in ids) assertEquals(id.value, id in drawings, IconAnatomyGen.of(id) != null)
        assertNull(IconAnatomyGen.of(IconId("")))
        assertEquals(drawings.toSet(), IconAnatomyGen.ids.toSet())
        assertEquals(98, IconAnatomyGen.ids.size)
    }

    @Test
    fun theInkIsTheInkOfTheIconTable() {
        for ((id, row) in rows) {
            val ink = requireNotNull(IconInkGen.of(id)) { id.value }
            assertEquals(id.value, ink.top, row.ink.t, 0.0)
            assertEquals(id.value, ink.bottom, row.ink.b, 0.0)
        }
    }

    @Test
    fun theBaseLiesInsideTheInkAndEveryBoxAndPointWithinTheReach() {
        for ((id, row) in rows) {
            assertTrue(id.value, inReach(row.ink))
            row.base?.let { assertTrue(id.value, inReach(it) && inside(it, row.ink)) }
            for (mark in row.marks) {
                assertTrue(id.value, inReach(mark.box))
                // A mark's box is exact, the ink measured on a grid of 1/12 unit.
                assertTrue(id.value, inside(mark.box, row.ink, slack = 0.1))
            }
            for (gap in row.gaps) assertTrue(id.value, inReach(gap.a) && inReach(gap.b))
        }
        val parts = IconAnatomyGen.overlaps.flatMap { it.icons }
            .flatMap { listOfNotNull(it.start, it.route, it.end, it.mark) }
        val corners = IconAnatomyGen.modifiers.map { it.box }
        for (box in parts + corners) assertTrue(box.toString(), inReach(box))
    }

    @Test
    fun marksArePresentExactlyWhereTheDrawingHasMarks() {
        var marked = 0
        for ((id, row) in rows) {
            val ink = IconInkGen.of(id)
            val hasMarks = row.marks.isNotEmpty()
            if (hasMarks) marked++
            assertEquals(id.value, hasMarks, row.base != null)
            // A mark makes the ink taller than the shape it is placed by.
            assertEquals(id.value, hasMarks, IconInkGen.shapeOf(id) != ink)
            if (hasMarks) assertTrue(id.value, row.base != row.ink)
        }
        assertEquals(59, marked)
        assertEquals(79, rows.sumOf { (_, row) -> row.marks.size })
    }

    @Test
    fun everyMarkHasItsGapFirstThenTheGapsInsideTheShape() {
        for ((id, row) in rows) {
            val kinds = row.gaps.map { it.kind }
            assertEquals(id.value, row.marks.map { it.kind }, kinds.take(row.marks.size))
            assertTrue(id.value, kinds.drop(row.marks.size).all { it == null })
            for (gap in row.gaps) {
                assertTrue(id.value, gap.units >= 0.0)
                val px = listOf(gap.px36, gap.px33, gap.px29)
                if (gap.inside) {
                    assertTrue(id.value, px.all { it == null })
                } else {
                    assertTrue(id.value, px.all { it != null && it >= 0.0 })
                }
            }
        }
        val bar = IconAnatomyGen.of(IconIds.AC_AVG_TIPS_SPEED)!!.gaps.first()
        assertEquals(MarkKind.BAR, bar.kind)
        assertEquals(listOf(bar.px36, bar.px33, bar.px29), listOf(36, 33, 29).map(bar::pxAt))
    }

    @Test
    fun aBadgeHasARingAndNoShapeEveryOtherMarkItsShapes() {
        var badges = 0
        for ((id, row) in rows) {
            for (mark in row.marks) {
                if (mark.kind == MarkKind.BADGE) {
                    badges++
                    assertTrue(id.value, mark.shapes.isEmpty())
                    val ring = requireNotNull(mark.ring) { id.value }
                    assertEquals(id.value, ring.width, ring.height, 1e-9)
                    assertTrue(id.value, inside(ring, mark.box))
                } else {
                    assertNull(id.value, mark.ring)
                    assertTrue(id.value, mark.shapes.isNotEmpty())
                    assertTrue(id.value, mark.shapes.all { it.d.startsWith("M") })
                }
            }
        }
        assertEquals(31, badges)
        val target = IconAnatomyGen.of(IconIds.WK_TGT_MOD_14_TR_BOLT)!!.marks.single()
        assertEquals(listOf(true, false), target.shapes.map { it.evenOdd })
    }

    @Test
    fun fiveMarksKeepAPlaceOfTheirOwn() {
        val own = rows.flatMap { (id, row) ->
            row.marks.filter { it.own }.map { id to it.kind }
        }
        assertEquals(
            setOf(
                IconIds.LS_BADGE_DISTANCE to MarkKind.BADGE,
                IconIds.LS_LAST_DISTANCE to MarkKind.BADGE,
                IconIds.LS_LAST_ASCENT to MarkKind.CHECK,
                IconIds.LS_BADGE_MAX_ELEV to MarkKind.TRIANGLE,
                IconIds.LS_BADGE_MIN_ELEV to MarkKind.TRIANGLE,
            ),
            own.toSet(),
        )
        assertEquals(5, own.size)
    }

    @Test
    fun everyModifierIsTheMarkOfItsExample() {
        val rows = IconAnatomyGen.modifiers
        assertEquals(
            listOf(ModifierPlace.TOP, ModifierPlace.BOTTOM),
            rows.map { it.place }.distinct(),
        )
        assertEquals(7, rows.count { it.place == ModifierPlace.TOP })
        assertEquals(8, rows.count { it.place == ModifierPlace.BOTTOM })
        for (row in rows) {
            val marks = IconAnatomyGen.of(row.example)!!.marks.filter { it.kind == row.mark }
            assertEquals(row.toString(), 1, marks.size)
            assertEquals(row.toString(), marks.single().box, row.box)
        }
        for (place in ModifierPlace.entries) {
            val kinds = rows.filter { it.place == place }.map { it.kind }
            assertEquals(place.name, kinds.distinct(), kinds)
        }
        val own = rows.filter { it.own }.map { it.place to it.kind }
        assertEquals(
            listOf(
                ModifierPlace.TOP to ModifierKind.AVERAGE_BAR,
                ModifierPlace.BOTTOM to ModifierKind.LAP_DISTANCE,
            ),
            own,
        )
    }

    @Test
    fun theDistanceFamilyDrawsItsPartsInsideEachIcon() {
        val group = IconAnatomyGen.overlaps.single()
        assertEquals(OverlapFamily.DISTANCE, group.family)
        assertEquals(6, group.icons.size)
        for (icon in group.icons) {
            val ink = requireNotNull(IconAnatomyGen.of(icon.id)) { icon.id.value }.ink
            for (part in listOfNotNull(icon.start, icon.route, icon.end, icon.mark)) {
                assertTrue(icon.id.value, inside(part, ink))
            }
            assertTrue(icon.id.value, icon.bend in icon.route.l..icon.route.r)
            assertTrue(icon.id.value, icon.runEnd in icon.route.l..icon.route.r)
        }
        assertEquals(
            listOf(IconIds.LS_LAST_DISTANCE),
            group.icons.filter { it.mark != null }.map { it.id },
        )
    }

    private companion object {
        /** The reach of every mark past the 38-unit box: 1 unit left, right and below, 2 up. */
        val REACH = UnitBox(-1.0, -2.0, 39.0, 39.0)
    }
}

package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.MarkBox
import com.alex.karoo.doppio.app.field.MarkKind
import com.alex.karoo.doppio.app.field.UnitBox
import com.alex.karoo.doppio.app.field.gen.IconAnatomyGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkAlignmentTest {
    private fun mark(
        kind: MarkKind,
        l: Double,
        t: Double,
        r: Double,
        b: Double,
        own: Boolean = false,
    ) = MarkBox(kind, UnitBox(l, t, r, b), own, emptyList())

    private fun top(t: Double = -1.0, r: Double = 39.0) = mark(MarkKind.TRIANGLE, 28.0, t, r, 6.0)

    private fun edges(alignment: MarkAlignment, mark: MarkBox) =
        UnitEdge.entries.map { alignment.of(mark, it) }

    private val allOk = List(4) { EdgeAlign.OK }

    @Test
    fun aSetThatSharesEveryEdgeIsAligned() {
        val set = List(3) { top() }
        val alignment = MarkAlignment(set)
        set.forEach { assertEquals(allOk, edges(alignment, it)) }
    }

    @Test
    fun oneStrayEdgeTurnsThatEdgeOffOnTheWholeSet() {
        val stray = top(t = 0.0)
        val set = listOf(top(), stray, top())
        val alignment = MarkAlignment(set)
        val expected = listOf(EdgeAlign.OK, EdgeAlign.OFF, EdgeAlign.OK, EdgeAlign.OK)
        set.forEach { assertEquals(expected, edges(alignment, it)) }
    }

    @Test
    fun edgesWithinTheToleranceAreTheSame() {
        val near = top(r = 39.01)
        assertEquals(allOk, edges(MarkAlignment(listOf(top(), near)), near))
        val far = top(r = 39.03)
        assertEquals(EdgeAlign.OFF, MarkAlignment(listOf(top(), far)).of(far, UnitEdge.RIGHT))
    }

    @Test
    fun anOwnMarkIsOwnAndPullsNoSetOff() {
        val own = mark(MarkKind.TRIANGLE, 28.0, 1.0, 39.0, 8.0, own = true)
        val set = listOf(top(), own, top())
        val alignment = MarkAlignment(set)
        assertEquals(List(4) { EdgeAlign.OWN }, edges(alignment, own))
        assertEquals(allOk, edges(alignment, set[0]))
    }

    @Test
    fun topAndBottomMarksAreSetsOfTheirOwn() {
        val bottom = mark(MarkKind.TRIANGLE, 28.0, 32.0, 39.0, 39.0)
        val alignment = MarkAlignment(listOf(top(), bottom))
        assertEquals(allOk, edges(alignment, top()))
        assertEquals(allOk, edges(alignment, bottom))
        assertFalse(MarkAlignment.low(top().box))
        assertTrue(MarkAlignment.low(bottom.box))
    }

    @Test
    fun theNumberSignCountsAsALapBadge() {
        val badge = mark(MarkKind.BADGE, 26.0, 25.21, 39.0, 39.0)
        val sign = mark(MarkKind.NUMBER, 26.5, 25.21, 39.0, 39.0)
        val alignment = MarkAlignment(listOf(badge, sign))
        assertEquals(EdgeAlign.OFF, alignment.of(badge, UnitEdge.LEFT))
        assertEquals(EdgeAlign.OFF, alignment.of(sign, UnitEdge.LEFT))
        assertEquals(EdgeAlign.OK, alignment.of(badge, UnitEdge.TOP))
    }

    @Test
    fun kindsAreSetsOfTheirOwn() {
        val check = mark(MarkKind.CHECK, 28.0, -1.0, 39.0, 7.0)
        val alignment = MarkAlignment(listOf(top(), check))
        assertEquals(allOk, edges(alignment, check))
        assertEquals(allOk, edges(alignment, top()))
    }

    @Test
    fun aMarkInNoSetAgreesWithItself() {
        assertEquals(allOk, edges(MarkAlignment(emptyList()), top()))
    }

    @Test
    fun onThePageTheLapElevationTrianglesAreOwnAndTheTopTrianglesAgree() {
        val alignment = MarkAlignment.page()
        for (id in listOf(IconIds.LS_BADGE_MAX_ELEV, IconIds.LS_BADGE_MIN_ELEV)) {
            val triangle = IconAnatomyGen.of(id)!!.marks.single { it.kind == MarkKind.TRIANGLE }
            assertEquals(id.value, List(4) { EdgeAlign.OWN }, edges(alignment, triangle))
        }
        val tops = IconFamilies.ids.flatMap { IconAnatomyGen.of(it)!!.marks }
            .filter { it.kind == MarkKind.TRIANGLE && !it.own && !MarkAlignment.low(it.box) }
        assertTrue(tops.size > 4)
        tops.forEach { assertEquals(allOk, edges(alignment, it)) }
        val own = IconFamilies.ids.flatMap { IconAnatomyGen.of(it)!!.marks }.filter { it.own }
        assertEquals(5, own.size)
    }
}

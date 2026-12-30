package com.alex.karoo.doppio.app.field.view

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.field.view.FieldSkeleton.Bone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The skeletons' shapes stay inside the card and apart, and stand where a field of their layout
 * draws what they stand for: main icon, second icon, name, second value, main value.
 */
class FieldSkeletonTest {
    private val border = FieldTokensGen.page.borderWidth.toFloat()
    private val midX = PreviewCell.W / 2f
    private val midY = PreviewCell.H / 2f

    @Test
    fun eachLayoutHasItsOwn() {
        assertSame(FieldSkeleton.BASELINE, FieldSkeleton.bones(Layout.BASELINE))
        assertSame(FieldSkeleton.HEADER, FieldSkeleton.bones(Layout.HEADER))
        for (layout in Layout.entries) assertEquals(5, FieldSkeleton.bones(layout).size)
    }

    @Test
    fun everyShapeIsInsideTheCardsBorder() = forEachBone { b ->
        assertTrue("$b", b.x >= border && b.y >= border)
        assertTrue("$b", b.x + b.w <= PreviewCell.W - border)
        assertTrue("$b", b.y + b.h <= PreviewCell.H - border)
    }

    @Test
    fun noShapeReachesIntoACardCorner() {
        val r = FieldTokensGen.page.cornerRadius.toFloat()
        forEachBone { b ->
            for (x in listOf(b.x, b.x + b.w)) for (y in listOf(b.y, b.y + b.h)) {
                assertTrue("$b at $x, $y", insideRounded(x, y, r))
            }
        }
    }

    @Test
    fun aRadiusNeverPassesHalfItsShape() = forEachBone { b ->
        assertFalse("$b", b.r * 2 > minOf(b.w, b.h))
    }

    @Test
    fun noTwoShapesTouch() {
        for (layout in Layout.entries) {
            val bones = FieldSkeleton.bones(layout)
            for (i in bones.indices) for (j in i + 1 until bones.size) {
                val a = bones[i]
                val b = bones[j]
                val apart = a.x + a.w < b.x || b.x + b.w < a.x || a.y + a.h < b.y ||
                    b.y + b.h < a.y
                assertTrue("$layout: $a and $b", apart)
            }
        }
    }

    @Test
    fun bothDrawTheMainValueInOnePlaceAtTheBottomRight() {
        val main = FieldSkeleton.BASELINE[MAIN]
        assertEquals(main, FieldSkeleton.HEADER[MAIN])
        assertTrue(centreX(main) > midX && centreY(main) > midY)
    }

    @Test
    fun baselineIconsSideBySideNameTopRightSecondBesideTheMainOnOneLine() {
        val b = FieldSkeleton.BASELINE
        assertEquals(b[ICON].y, b[ICON2].y)
        assertTrue(b[ICON].x + b[ICON].w < b[ICON2].x)
        assertTrue(centreX(b[NAME]) > midX && centreY(b[NAME]) < midY)
        assertTrue(b[SECOND].x + b[SECOND].w < b[MAIN].x)
        assertEquals(b[SECOND].y + b[SECOND].h, b[MAIN].y + b[MAIN].h)
    }

    @Test
    fun headerIconsOneUnderTheOtherNameThenSecondOnTheRight() {
        val h = FieldSkeleton.HEADER
        assertEquals(h[ICON].x, h[ICON2].x)
        assertTrue(h[ICON].y + h[ICON].h < h[ICON2].y)
        // KE-99: the second value stands on the right, under the name, as the name ends.
        assertTrue(centreX(h[SECOND]) > midX)
        assertEquals(right(h[NAME]), right(h[SECOND]))
        assertTrue(h[NAME].y + h[NAME].h < h[SECOND].y)
        assertTrue(h[SECOND].y + h[SECOND].h < h[MAIN].y)
    }

    /** The lines of a row stand where the engine puts them, and each part between its own two. */
    @Test
    fun aRowIsOneCardWithALineBetweenItsParts() {
        val row = FieldSkeleton.row(listOf(true, true, true), icons = true)
        assertEquals(SpecialCell.W to SpecialCell.H, row.w to row.h)
        assertEquals(listOf(159, 318), row.lines)
        assertEquals(15, row.bones.size)
        row.bones.chunked(5).forEachIndexed { i, part ->
            val left = i * (SpecialCell.CARD_W - border)
            for (b in part) {
                assertTrue("$b", b.x >= left + border)
                assertTrue("$b", b.x + b.w <= left + SpecialCell.CARD_W - border)
                assertTrue("$b", b.y >= border && b.y + b.h <= row.h - border)
            }
        }
    }

    @Test
    fun aRowLeavesOutWhatACardDoesNotDraw() {
        val row = FieldSkeleton.row(listOf(true, false), icons = true)
        assertEquals(FieldSkeleton.ROW_CARD, row.bones.take(5))
        assertEquals(5 + 3, row.bones.size)
        assertEquals(3 + 2, FieldSkeleton.row(listOf(true, false), icons = false).bones.size)
    }

    /** An empty card has no shapes, and the others stay where they are (KE-221). */
    @Test
    fun anEmptyCardHasNoShapes() {
        val whole = FieldSkeleton.row(listOf(true, true, true), icons = true)
        val part = FieldSkeleton.row(listOf(true, null, true), icons = true)
        assertEquals(whole.bones.take(5) + whole.bones.takeLast(5), part.bones)
        assertEquals(whole.lines, part.lines)
    }

    /** The row in small is as wide as the picture of a list, with its lines and its corners. */
    @Test
    fun theSmallRowIsTheRowAsWideAsAListsPicture() {
        val seconds = listOf(true, false, true)
        val small = FieldSkeleton.smallRow(seconds, icons = true)
        assertEquals(PreviewCell.W to 74, small.w to small.h)
        val scale = PreviewCell.W / SpecialCell.W.toFloat()
        assertEquals(scale, small.round)
        assertEquals(listOf(79, 158), small.lines)
        val whole = FieldSkeleton.row(seconds, icons = true)
        assertEquals(whole.bones.size, small.bones.size)
        for ((b, s) in whole.bones.zip(small.bones)) {
            assertEquals(b.x * scale, s.x, 1e-3f)
            assertEquals(b.y * scale, s.y, 1e-3f)
            assertEquals(b.w * scale, s.w, 1e-3f)
        }
    }

    /** A card alone has the shapes it has in the row, in a field as wide as that card. */
    @Test
    fun aCardAloneIsItsPartOfTheRow() {
        for (second in listOf(true, false)) for (icons in listOf(true, false)) {
            val alone = FieldSkeleton.rowCard(second, icons)
            assertEquals(SpecialCell.CARD_W to SpecialCell.H, alone.w to alone.h)
            assertEquals(emptyList<Int>(), alone.lines)
            val row = FieldSkeleton.row(listOf(second, true, true), icons)
            assertEquals(row.bones.take(alone.bones.size), alone.bones)
        }
    }

    private fun forEachBone(check: (Bone) -> Unit) {
        for (layout in Layout.entries) FieldSkeleton.bones(layout).forEach(check)
    }

    private fun centreX(b: Bone) = b.x + b.w / 2
    private fun centreY(b: Bone) = b.y + b.h / 2
    private fun right(b: Bone) = b.x + b.w

    /** Whether ([x], [y]) is inside the cell's rounded card of radius [r], clear of its border. */
    private fun insideRounded(x: Float, y: Float, r: Float): Boolean {
        val cx = x.coerceIn(r, PreviewCell.W - r)
        val cy = y.coerceIn(r, PreviewCell.H - r)
        val dx = x - cx
        val dy = y - cy
        return dx * dx + dy * dy <= (r - border) * (r - border)
    }

    private companion object {
        const val ICON = 0
        const val ICON2 = 1
        const val NAME = 2
        const val SECOND = 3
        const val MAIN = 4
    }
}

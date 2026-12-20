package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.layout.HeaderLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max

/**
 * Header's second icon has one place per cell ([SecondIconPlace.FIXED]), set by the icons that
 * reach furthest: the tallest shape, and the ink that reaches furthest above and below a shape's
 * centre over Header's drawings, the last-lap drawings left out (their check is to stand apart).
 * Read here from the tables, so a redrawn icon that reaches further fails until the place is
 * worked out again. With the legend column (KE-141) the marks reach less than the shapes need:
 * the second icon stands closer to the main icons than with today's corner marks.
 */
class SecondIconPlaceTest {
    @Test
    fun thePlaceReadsTheIconsThatReachFurthest() {
        val ink = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen)
        val ids = ValueTableGen.rows.flatMap { it.icons + listOfNotNull(it.secondIcon) }
            .flatMap { id ->
                listOf(false, true).map { HeaderIconsGen.place(IconChoicesGen, id, it) }
            }
            .toSet()
        assertTrue("no drawings", ids.size > 50)
        var tallest = 0.0
        var below = 0.0
        var above = 0.0
        for (id in ids) {
            val box = ink.of(id) ?: continue
            val shape = ink.shapeOf(id) ?: box
            tallest = maxOf(tallest, shape.bottom - shape.top)
            if (HeaderIconsGen.all.any { it.id == id && it.check }) continue
            val centre = (shape.top + shape.bottom) / 2
            below = maxOf(below, box.bottom - centre)
            above = maxOf(above, centre - box.top)
        }
        assertEquals(HeaderLayout.TALLEST_SHAPE, tallest, EPS)
        // Average power's bar reaches furthest above, lap descent's badge below: 34.41 units
        // over the Header set's exact shapes, a few hundredths less over today's measured ones.
        assertEquals(17.0, above, 0.05)
        assertEquals(17.41, below, 0.05)
        assertTrue(above + below <= HeaderIconsGen.reach() + EPS)
        assertEquals(34.41, HeaderIconsGen.reach(), 0.05)
        assertTrue(HeaderIconsGen.reach() < HeaderLayout.TALLEST_SHAPE + 2.0)
    }

    /** The second icon moves up by the difference to today's corner marks: 5.78 px at 29. */
    @Test
    fun theSecondIconStandsCloserThanWithCornerMarks() {
        val reach = HeaderIconsGen.reach()
        fun apart(box: Double, marks: Double): Double {
            val k = box / 38.0
            return max(3.0 + HeaderLayout.TALLEST_SHAPE * k, 1.0 + marks * k)
        }
        val today = 21.5 + 22.54
        assertEquals(5.78, apart(29.0, today) - apart(29.0, reach), 0.01)
        assertEquals(6.86, apart(33.0, today) - apart(33.0, reach), 0.01)
        assertEquals(7.66, apart(36.0, today) - apart(36.0, reach), 0.01)
    }

    private companion object {
        const val EPS = 1e-6
    }
}

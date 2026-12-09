package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.layout.HeaderLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The second icon's one place per cell ([SecondIconPlace.FIXED]) is set by the icons that reach
 * furthest: the tallest shape, and the ink that reaches furthest below and above a shape's
 * centre, over the drawings a field can show with Icon marks at the bottom and the lap average
 * bar on, the last-lap drawings left out (their check is to stand apart). Read here from the
 * tables, so a redrawn icon that reaches further fails until the place is worked out again.
 */
class SecondIconPlaceTest {
    @Test
    fun thePlaceReadsTheIconsThatReachFurthest() {
        val ids = ValueTableGen.rows.flatMap { it.icons }
            .map { IconChoicesGen.place(it, MarkPlace.BOTTOM, lapAvgBar = true) }
            .toSet()
            .filterNot { it.value.startsWith("ls_past_check_") || it.value.startsWith("ls_last_") }
        assertTrue("no drawings", ids.size > 50)
        var tallest = 0.0
        var below = 0.0
        var above = 0.0
        for (id in ids) {
            val ink = IconInkGen.of(id) ?: continue
            val shape = IconInkGen.shapeOf(id) ?: ink
            val centre = (shape.top + shape.bottom) / 2
            tallest = maxOf(tallest, shape.bottom - shape.top)
            below = maxOf(below, ink.bottom - centre)
            above = maxOf(above, centre - ink.top)
        }
        assertEquals(HeaderLayout.TALLEST_SHAPE, tallest, EPS)
        assertEquals(HeaderLayout.INK_BELOW_SHAPE, below, EPS)
        assertEquals(HeaderLayout.INK_ABOVE_SHAPE, above, EPS)
    }

    private companion object {
        const val EPS = 1e-6
    }
}

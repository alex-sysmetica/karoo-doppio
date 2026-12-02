package com.alex.karoo.doppio.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Where each option of a segmented control sits: its own width, 5 px inside, 8 px apart. */
class SegmentedTest {
    /** The 432 × 76 box of the content column, at x 24. */
    private val box = RectPx(x = 24.0, y = 300.0, w = 432.0, h = 76.0)

    private fun seg(widths: List<Double>, options: List<String> = listOf("A", "B", "C")) =
        Segmented(ElementId("seg-zc"), box, options = options, selected = 0, widths = widths)

    @Test
    fun eachOptionTakesItsOwnWidthAfterTheOnesBeforeIt() {
        val s = seg(listOf(120.0, 166.0, 120.0))
        assertEquals(RectPx(29.0, 305.0, 120.0, 66.0), s.optionRect(0))
        assertEquals(RectPx(157.0, 305.0, 166.0, 66.0), s.optionRect(1))
        assertEquals(RectPx(331.0, 305.0, 120.0, 66.0), s.optionRect(2))
    }

    /** Three equal widths: 135.33 px each, at x 29, 172.33 and 315.67. */
    @Test
    fun equalWidthsGiveTheEvenSplit() {
        val w = (432.0 - 10.0 - 16.0) / 3
        val s = seg(List(3) { w })
        for ((k, x) in listOf(29.0, 172.333, 315.667).withIndex()) {
            assertEquals(x, s.optionRect(k).x, 0.001)
            assertEquals(135.333, s.optionRect(k).w, 0.001)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun aWidthPerOptionIsRequired() {
        seg(listOf(203.0, 203.0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun anIndexThatIsNoOptionThrows() {
        seg(listOf(120.0, 166.0, 120.0)).optionRect(3)
    }
}

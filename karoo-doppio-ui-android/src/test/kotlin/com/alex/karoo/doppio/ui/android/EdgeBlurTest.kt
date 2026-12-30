package com.alex.karoo.doppio.ui.android

import com.alex.karoo.doppio.ui.android.EdgeBlur.Edge
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which blurred edge is over a view that draws itself anew many times a second (KE-214). */
class EdgeBlurTest {
    /** The large zone bar near the top of its page, from 220 to 316. */
    private fun over(scroll: Int): List<Edge> =
        Edge.entries.filter { it.isOver(top = 220f, bottom = 316f, scroll = scroll) }

    @Test
    fun aPageAtRestHasNoEdgeOverItsBar() {
        assertEquals(emptyList<Edge>(), over(0))
    }

    @Test
    fun onlyTheHeadIsOverItWhileItGoesOutAtTheTop() {
        assertEquals(emptyList<Edge>(), over(220 - Dims.HEAD_H))
        assertEquals(listOf(Edge.TOP), over(221 - Dims.HEAD_H))
        assertEquals(listOf(Edge.TOP), over(315))
        assertEquals(emptyList<Edge>(), over(316))
    }

    @Test
    fun theFootIsOverWhatIsAtTheScreensEnd() {
        fun foot(top: Int, bottom: Int) = Edge.BOTTOM.isOver(top.toFloat(), bottom.toFloat(), 0)
        assertEquals(false, foot(Dims.FOOT_Y - 90, Dims.FOOT_Y))
        assertEquals(true, foot(Dims.FOOT_Y - 90, Dims.FOOT_Y + 1))
        assertEquals(true, foot(Dims.SCREEN_H - 1, Dims.SCREEN_H + 90))
        assertEquals(false, foot(Dims.SCREEN_H, Dims.SCREEN_H + 90))
    }
}

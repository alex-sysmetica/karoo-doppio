package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.Key.DOWN
import com.alex.karoo.doppio.ui.Key.SELECT
import com.alex.karoo.doppio.ui.Key.UP
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TabMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A page that got shorter under the rider: the last section, its header at the top of the list,
 * is folded, and the page stands past its new end. The fold leaves it there. From then on it only
 * goes back towards its end, as far as the finger or the key moves it, never at once (KE-163).
 */
class FoldedPageTest {
    /**
     * Two sections under a 150 px inset, as the value picker. With both open the page scrolls to
     * 1896. With the last one folded it scrolls to 996: 454 less than the 1450 at which the header
     * h1 sits at the inset.
     */
    private fun rig() = Rig(
        "list" to {
            topInset = 150
            stop("h0", 200.0)
            repeat(10) { stop("a$it", 300.0 + 100 * it) }
            stop("h1", 1600.0) {
                val folded = if ("h1" in it.view.folded) emptySet() else setOf("h1")
                Outcome(view = it.view.copy(folded = folded))
            }
            if ("h1" !in ctx.view.folded) repeat(9) { stop("b$it", 1700.0 + 100 * it) }
        },
    )

    /** h1 at the inset, folded by a tap: the ring is hidden, the focus is h1. */
    private fun foldedByTap(): Rig = rig().open("list").also {
        it.send(ShellEvent.PageDrag(-1450))
        it.send(ShellEvent.Tap(StopId("h1")))
    }

    /** The same by the keys: ● lands the ring on h1, then folds. */
    private fun foldedByKey(): Rig = rig().open("list", ring = true).also {
        it.send(ShellEvent.PageDrag(-1450))
        it.press(SELECT, SELECT)
    }

    @Test
    fun aFoldLeavesThePageWhereItIs() {
        val rig = foldedByTap()
        assertEquals(setOf("h1"), rig.top.view.folded)
        assertEquals(1450, rig.top.scroll)
        assertEquals("its end is at 996 now", 1796, rig.last.frame.screen.contentHeight)
    }

    @Test
    fun aDragMovesThePageAsFarAsTheFinger() {
        val rig = foldedByTap()
        rig.send(ShellEvent.PageDrag(1))
        assertEquals("one px, not 454", 1449, rig.top.scroll)
        rig.send(ShellEvent.PageDrag(-30))
        assertEquals("no further from the end", 1449, rig.top.scroll)
        rig.send(ShellEvent.PageDrag(700))
        assertEquals("past the end no more", 749, rig.top.scroll)
        rig.send(ShellEvent.PageDrag(-700))
        assertEquals("from there the end holds", 996, rig.top.scroll)
    }

    /** The header is cut by the inset, on the side ▼ does not look at, and is the last stop. */
    @Test
    fun downLandsOnAHeaderFoldedWhileHalfUnderTheInset() {
        val rig = rig().open("list")
        rig.send(ShellEvent.PageDrag(-1480))
        rig.send(ShellEvent.Tap(StopId("h1")))
        rig.send(ShellEvent.PageDrag(1))
        assertEquals(1479, rig.top.scroll)
        rig.press(DOWN)
        assertTrue(rig.state.ring)
        assertEquals("h1", rig.focus)
        assertEquals("whole under the inset", 1434, rig.top.scroll)
    }

    /** A page can get shorter without a press, as when its texts change, and show no stop. */
    @Test
    fun downLandsOnTheLastStopWhenThePagePastItsEndShowsNone() {
        val rig = rig().open("list").top {
            it.copy(scroll = 1700, dragged = true, view = it.view.copy(folded = setOf("h1")))
        }
        rig.press(DOWN)
        assertEquals("h1", rig.focus)
        assertEquals(1434, rig.top.scroll)
    }

    @Test
    fun aDragOverTheShownScreenDoesTheSame() {
        val rig = foldedByTap()
        val shown = rig.last.frame.screen
        assertEquals(1449, rig.send(ShellEvent.PageDrag(1), shown).frame.scroll)
        assertTrue(rig.builds.isEmpty())
    }

    @Test
    fun downAfterATapShowsTheRingAndKeepsTheHeaderWhole() {
        val rig = foldedByTap()
        rig.send(ShellEvent.PageDrag(1))
        rig.press(DOWN)
        assertTrue(rig.state.ring)
        assertEquals("h1", rig.focus)
        assertEquals("only the margin under the inset", 1434, rig.top.scroll)
        rig.press(DOWN)
        assertEquals("h1 is the last stop: nothing to scroll to", 1434, rig.top.scroll)
    }

    @Test
    fun downOnTheFoldedHeaderLeavesThePageAndItsTabIsIdle() {
        val rig = foldedByKey()
        assertEquals(setOf("h1"), rig.top.view.folded)
        assertEquals(1434, rig.top.scroll)
        rig.store.arrows = true
        rig.press(DOWN)
        assertEquals("h1", rig.focus)
        assertEquals(1434, rig.top.scroll)
        assertEquals(TabMark.IDLE, rig.last.frame.tabs?.down)
    }

    @Test
    fun upGoesBackStopByStop() {
        val rig = foldedByKey()
        val scrolls = List(4) { rig.press(UP).frame.scroll }
        // a9 at 1200, a8, a7, a6, each 16 px under the inset.
        assertEquals(listOf("a6", listOf(1034, 934, 834, 734)), listOf(rig.focus, scrolls))
    }

    @Test
    fun theKeysOfAPageWithoutStopsGoBackByTheirStep() {
        val rig = Rig("text" to { box("words", 100.0, h = 1500.0) }).open("text")
            .top { it.copy(scroll = 1450) }
        rig.press(DOWN)
        assertEquals(1450, rig.top.scroll)
        rig.press(UP)
        assertEquals(1450 - EngineDims.STEP_PAGE, rig.top.scroll)
    }

    @Test
    fun aFocusAPressSetsOnAPageItMadeShorterEndsAtThePagesEnd() {
        val rig = Rig(
            "rows" to {
                val gone = "gone" in ctx.view.folded
                stop("a", 700.0)
                stop("b", 1300.0) {
                    Outcome(focus = StopId("a"), view = it.view.copy(folded = setOf("gone")))
                }
                contentHeight = if (gone) 1000 else 2600
            },
        ).open("rows", ring = true).top { it.copy(focus = StopId("b"), scroll = 900) }
        rig.press(SELECT)
        assertEquals("a", rig.focus)
        assertEquals("the end, with a whole", 200, rig.top.scroll)
        assertFalse(rig.top.dragged)
    }
}

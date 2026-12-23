package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Key.BACK
import com.alex.karoo.doppio.ui.Key.DOWN
import com.alex.karoo.doppio.ui.Key.SELECT
import com.alex.karoo.doppio.ui.Key.UP
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TabMark
import com.alex.karoo.doppio.ui.Tabs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rule 27 (KE-115): after a finger drag, while the rider does not see all of the focus, ▲, ▼
 * and ● land the focus on what the rider sees, so the page goes on from where the finger left it
 * instead of scrolling back to the focus.
 *
 * Unless a test sets a top inset, the rider sees y 0 to 683 (`Dims.PILL_Y`) of the screen, and
 * a focus is kept whole in the band y 16 to 664.
 */
class DragLandTest {
    /** 20 stops `a0` … `a19` from y 100, 100 px apart, 60 px high. */
    private fun FrameBuilder.rows() = repeat(20) { stop("a$it", 100.0 + 100 * it) }

    /** A stop over 1260 px of text and one under it, then a tail: p at y 100, q at y 1500. */
    private fun FrameBuilder.far() {
        stop("p", 100.0)
        box("text", 170.0, h = 1260.0)
        stop("q", 1500.0)
        box("tail", 1700.0)
    }

    private fun drag(rig: Rig, to: Int): Rig = rig.also {
        it.send(ShellEvent.PageDrag(it.top.scroll - to))
        assertEquals(to, it.last.frame.scroll)
    }

    @Test
    fun theKeysLandOnTheFirstStopShownWhole() {
        val rig = Rig("rows" to { rows() })

        // At scroll 1010, a9 (y 1000) is cut by the screen's top; a10 (y 1100) shows at 90.
        drag(rig.open("rows"), 1010)
        assertTrue(rig.top.dragged)
        rig.press(DOWN)
        assertEquals("a10", rig.focus)
        assertEquals("the page stays", 1010, rig.last.frame.scroll)
        assertTrue("the ring shows", rig.last.frame.ring)
        assertTrue("▼ sets moved: the pill comes with the ring", rig.top.moved)
        assertEquals(PillWord.OPEN, rig.pill)
        assertFalse(rig.top.dragged)

        drag(rig.open("rows", ring = true), 1010)
        rig.press(UP)
        assertEquals("▲ lands on the first stop shown whole too", "a10", rig.focus)
        assertEquals(1010, rig.last.frame.scroll)
        assertEquals("then goes on up", "a9", rig.press(UP).frame.focus?.id)

        drag(rig.open("rows", ring = true), 1010)
        rig.press(SELECT)
        assertEquals("a10", rig.focus)
        assertEquals(1010, rig.last.frame.scroll)
        assertEquals("● pressed nothing", emptyList<String>(), rig.store.pressed)
        assertFalse("● leaves moved as it was (rule 20)", rig.top.moved)
        assertNull(rig.pill)
        rig.press(SELECT)
        assertEquals("the next ● presses what the rider sees", listOf("a10"), rig.store.pressed)
    }

    @Test
    fun aStopShownWholeInTheMarginIsLandedOnAndKeptWhole() {
        // At scroll 990, a9 shows at 10 … 70: all of it, though above the band's 16 px margin.
        val rig = Rig("rows" to { rows() })
        drag(rig.open("rows"), 990)
        rig.press(DOWN)
        assertEquals("a9", rig.focus)
        assertEquals("kept whole: 6 px", 984, rig.last.frame.scroll)
    }

    @Test
    fun aDragThatLeavesTheFocusInSightChangesNothing() {
        val rig = Rig("rows" to { rows() })

        drag(rig.open("rows", ring = true).top { it.copy(focus = StopId("a2")) }, 50)
        assertEquals("a3", rig.press(DOWN).frame.focus?.id)
        assertFalse(rig.top.dragged)

        drag(rig.open("rows"), 50)
        rig.press(DOWN)
        assertEquals("the first ▼ shows the ring where it was (rule 8)", "a0", rig.focus)
        assertTrue(rig.last.frame.ring)
        assertEquals(50, rig.last.frame.scroll)
    }

    @Test
    fun aFewPixelsOffTheBandAfterAKeyIsStillInSight() {
        val rig = Rig("rows" to { rows() })

        // ▼ to a6 leaves its bottom on the band's edge, 664 at scroll 96; 5 px back, it is at 669.
        rig.open("rows", ring = true).top { it.copy(focus = StopId("a5")) }.press(DOWN)
        assertEquals(96, rig.last.frame.scroll)
        drag(rig, 91)
        assertEquals(PillWord.OPEN, rig.pill)
        assertEquals("a7", rig.press(DOWN).frame.focus?.id)

        // ▲ to a2 leaves its top on the band's edge, 16 at scroll 284; 3 px on, it is at 13.
        rig.open("rows", ring = true).top { it.copy(focus = StopId("a3"), scroll = 300) }
            .press(UP)
        assertEquals(284, rig.last.frame.scroll)
        drag(rig, 287)
        assertEquals("a1", rig.press(UP).frame.focus?.id)
    }

    @Test
    fun aDragThatDoesNotMoveThePageSetsNothing() {
        val rig = Rig("rows" to { rows() }).open("rows")
        rig.send(ShellEvent.PageDrag(80))
        assertEquals(0, rig.last.frame.scroll)
        assertFalse(rig.top.dragged)
    }

    @Test
    fun withNoStopShownWholeTheKeyTakesTheStopCutOnItsSide() {
        // At scroll 250, p shows at -150 … 50 and q at 650 … 710: both cut, neither whole.
        val rig = Rig(
            "cut" to {
                stop("p", 100.0, h = 200.0)
                box("text", 300.0, h = 590.0)
                stop("q", 900.0)
            },
        )

        drag(rig.open("cut", ring = true), 250)
        rig.press(DOWN)
        assertEquals("▼ takes the stop cut at the bottom", "q", rig.focus)
        assertEquals("kept whole", 296, rig.last.frame.scroll)

        drag(rig.open("cut", ring = true).top { it.copy(focus = StopId("q")) }, 250)
        rig.press(UP)
        assertEquals("▲ takes the stop cut at the top", "p", rig.focus)
        assertEquals(84, rig.last.frame.scroll)

        drag(rig.open("cut", ring = true), 250)
        rig.press(SELECT)
        assertEquals("● takes the last stop cut", "q", rig.focus)
        assertEquals(296, rig.last.frame.scroll)
        assertEquals(emptyList<String>(), rig.store.pressed)
    }

    @Test
    fun aKeyNeverScrollsThePageBack() {
        val rig = Rig("far" to { far() })

        // At 140 only p shows, cut at the top: ▼ scrolls on, not back up to p.
        drag(rig.open("far", ring = true), 140)
        assertEquals(340, rig.press(DOWN).frame.scroll)
        assertTrue(rig.top.dragged)

        // At 860 only q shows, cut at the bottom: ▲ scrolls on, not down to q.
        drag(rig.open("far", ring = true), 860)
        assertEquals(660, rig.press(UP).frame.scroll)
        assertTrue(rig.top.dragged)
    }

    @Test
    fun withNothingShownTheArrowsScrollOnAndSelectGoesBackToTheFocus() {
        // q (y 1500) shows once the scroll passes 817; p only under 160.
        val rig = Rig("far" to { far() })

        drag(rig.open("far"), 600)
        val down = List(3) { rig.press(DOWN).frame.scroll }
        assertEquals("200 px a press, then it lands", listOf(800, 1000, 1000), down)
        assertEquals("q", rig.focus)
        assertFalse(rig.top.dragged)

        drag(rig.open("far"), 700)
        val up = List(2) { rig.press(UP).frame.scroll }
        assertEquals("▲ scrolls on up the same way", listOf(500, 300), up)
        assertEquals("p", rig.focus)
        assertTrue("a press that only scrolls keeps the drag", rig.top.dragged)

        drag(rig.open("far"), 600)
        rig.press(SELECT)
        assertEquals("p", rig.focus)
        assertTrue(rig.last.frame.ring)
        assertEquals("● brings the focus back whole", 84, rig.last.frame.scroll)
        assertEquals(emptyList<String>(), rig.store.pressed)
    }

    @Test
    fun theContextualPillHidesAndTheTabsStayPlainWhileAKeyWouldLand() {
        val rig = Rig("rows" to { rows() })
        rig.store.arrows = true

        rig.open("rows", ring = true).press(DOWN, DOWN)
        assertEquals(PillWord.OPEN, rig.pill)
        drag(rig, 1010)
        assertNull("the pill would not press a2: it hides", rig.pill)
        assertEquals(Tabs(TabMark.UP, TabMark.DOWN), rig.last.frame.tabs)
        rig.send(ShellEvent.TapPill)
        assertEquals("a tap where it was is ●: it lands", "a10", rig.focus)
        assertEquals(emptyList<String>(), rig.store.pressed)
        assertEquals("it comes back on the stop it landed on", PillWord.OPEN, rig.pill)
    }

    @Test
    fun aFixedStopIsNeverLandedOnAndAFixedFocusGoesOnAsBefore() {
        // A chip strip and a Next pill, both fixed; the list starts under the strip's inset.
        val rig = Rig(
            "picker" to {
                topInset = 140
                (0..7).forEach { chip("c$it", 30 + 85 * it) }
                repeat(16) { stop("a$it", 200.0 + 100 * it) }
                next()
                start = "a0"
            },
        )

        // The rider sees from 140: at scroll 1000, a9 (y 1100) is at 100, a10 (y 1200) at 200.
        drag(rig.open("picker", ring = true), 1000)
        assertEquals("a10", rig.press(DOWN).frame.focus?.id)

        drag(rig.open("picker", ring = true).top { it.copy(focus = StopId("next")) }, 1000)
        rig.press(UP)
        assertEquals("from Next, ▲ goes to the last stop as before", "a15", rig.focus)

        // A chip cut by a sideways strip drag after a page drag: ▼ goes along the strip.
        drag(rig.open("picker", ring = true).top { it.copy(focus = StopId("c0")) }, 1000)
        rig.send(ShellEvent.StripDrag(0, -40))
        assertTrue(rig.top.dragged)
        assertEquals("c1", rig.press(DOWN).frame.focus?.id)
    }

    @Test
    fun withTheRingHiddenSelectPressesNextAfterADragToo() {
        val rig = Rig(
            "setup" to {
                rows()
                next { Outcome(go = Place("then")) }
            },
            "then" to { rows() },
        )

        // The rider sees Next, not the hidden focus: ● does what Next says (rule 9).
        drag(rig.open("setup"), 1010)
        assertEquals("then", rig.press(SELECT).frame.screen.id)
        assertFalse(rig.last.frame.ring)

        // Back, the page is where the finger left it, so ▼ still lands on what the rider sees.
        rig.press(BACK)
        assertEquals(1010, rig.last.frame.scroll)
        assertEquals("a10", rig.press(DOWN).frame.focus?.id)
        assertEquals(1010, rig.last.frame.scroll)

        // With the ring showing, ● lands as on any page.
        drag(rig.open("setup", ring = true), 1010)
        assertEquals("a10", rig.press(SELECT).frame.focus?.id)
        assertEquals("setup", rig.last.frame.screen.id)
    }

    @Test
    fun aTapOrAnOutcomeScrollEndsTheDragAndATargetWithoutOneDoesNot() {
        val rig = Rig(
            "rows" to {
                rows()
                target("top", 2200.0) { Outcome(scroll = 0) }
                target("noop", 2300.0) { null }
            },
        )

        drag(rig.open("rows"), 1000).send(ShellEvent.Tap(StopId("a12")))
        assertFalse(rig.top.dragged)

        drag(rig.open("rows"), 1000).send(ShellEvent.TapTarget(ElementId("noop")))
        assertTrue(rig.top.dragged)

        drag(rig.open("rows"), 1000).send(ShellEvent.TapTarget(ElementId("top")))
        assertFalse(rig.top.dragged)
        assertEquals(0, rig.last.frame.scroll)
    }

    @Test
    fun aFrameWithoutTheRingScrollsOnItsArrowsAsBefore() {
        val rig = Rig(
            "welcome" to {
                showsRing = false
                rows()
            },
        )
        drag(rig.open("welcome"), 1000)
        rig.press(DOWN)
        assertEquals("rule 25: 400 px, to the end", 1396, rig.last.frame.scroll)
        assertEquals("a0", rig.focus)
        assertFalse(rig.last.frame.ring)
    }
}

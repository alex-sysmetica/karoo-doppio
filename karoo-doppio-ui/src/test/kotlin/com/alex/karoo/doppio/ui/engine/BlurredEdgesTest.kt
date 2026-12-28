package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.Key.DOWN
import com.alex.karoo.doppio.ui.Key.UP
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.hidesAt
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * On a page with blurred edges the focus on the first stop that scrolls shows the page's top, its
 * heading with it, and from the end stop on its end, with the text under the last stop (KE-205).
 * The keys go through a page as the setup's language list: Skip, stops from y 160 on, 80 px
 * apart, a help text under them, and Next.
 */
class BlurredEdgesTest {
    /** Seven rows `a0` … `a6`, a help text that ends at 880: the page scrolls 216 px. */
    private fun FrameBuilder.list(blurs: Boolean, switch: Boolean = false, end: String? = null) {
        blursEdges = blurs
        topInset = Dims.INTRO_TOP
        endStop = end
        skip()
        box("heading", 76.0)
        repeat(7) { stop("a$it", 160.0 + 80 * it, h = 72.0) }
        if (switch) stop("switch", 730.0, h = 50.0) else box("switch", 730.0, h = 50.0)
        box("help", 820.0)
        next()
    }

    /** The page's scroll at each stop the focus comes to, by [keys]. */
    private fun Rig.walk(vararg keys: Key): List<Pair<String?, Int>> =
        keys.map { press(it).frame.let { f -> f.focus?.id to f.scroll } }

    @Test
    fun theLastStopShowsTheEndAndTheFirstTheTop() {
        val rig = Rig("list" to { list(blurs = true) })
        rig.open("list", ring = true)
        assertEquals(
            listOf("a0" to 0, "a1" to 0, "a2" to 0, "a3" to 0, "a4" to 0, "a5" to 0, "a6" to 216),
            rig.walk(DOWN, DOWN, DOWN, DOWN, DOWN, DOWN, DOWN),
        )
        assertEquals("Next stays at the end", listOf("next" to 216), rig.walk(DOWN))
        // Up: a row goes 16 px clear of the head, 88 px from the screen's top, and a0 to the top.
        assertEquals(
            listOf("a6" to 216, "a5" to 216, "a4" to 216, "a3" to 216, "a2" to 216, "a1" to 152,
                "a0" to 0),
            rig.walk(UP, UP, UP, UP, UP, UP, UP),
        )
    }

    @Test
    fun withoutBlurredEdgesAStopIsOnlyKeptWhole() {
        val rig = Rig("list" to { list(blurs = false) })
        rig.open("list", ring = true)
        rig.walk(DOWN, DOWN, DOWN, DOWN, DOWN, DOWN)
        assertEquals(listOf("a6" to 48), rig.walk(DOWN))
    }

    /** From the end stop on: the stop after it is on screen already, and the page stays. */
    @Test
    fun theEndStopMayComeBeforeTheLast() {
        val last = Rig("list" to { list(blurs = true, switch = true) })
        last.open("list", ring = true)
        last.walk(DOWN, DOWN, DOWN, DOWN, DOWN, DOWN)
        assertEquals(listOf("a6" to 48, "switch" to 216), last.walk(DOWN, DOWN))

        val end = Rig("list" to { list(blurs = true, switch = true, end = "a6") })
        end.open("list", ring = true)
        end.walk(DOWN, DOWN, DOWN, DOWN, DOWN, DOWN)
        assertEquals(
            listOf("a6" to 216, "switch" to 216, "next" to 216),
            end.walk(DOWN, DOWN, DOWN),
        )
    }

    /** A stop that the page's end would cut is kept whole instead. */
    @Test
    fun aStopTheEndWouldCutStaysWhole() {
        val rig = Rig(
            "long" to {
                blursEdges = true
                topInset = Dims.INTRO_TOP
                stop("a", 100.0)
                stop("b", 700.0)
                box("text", 800.0, h = 1000.0)
                next()
            },
        )
        rig.open("long", ring = true)
        assertEquals(listOf("b" to 96), rig.walk(DOWN))
    }

    /** A tap that just misses Skip must not pick the row that lies unreadable behind it. */
    @Test
    fun aTapWhereThePageCannotBeReadMeansNothing() {
        for (blurs in listOf(true, false)) {
            val rig = Rig("list" to { list(blurs) })
            rig.open("list", ring = true)
            rig.walk(DOWN)
            val page = rig.last.frame.screen
            assertFalse("at rest the heading is sharp", page.hidesAt(10, scroll = 0))
            assertEquals(blurs, page.hidesAt(Dims.HEAD_H - 1, scroll = 1))
            assertFalse(page.hidesAt(Dims.HEAD_H, scroll = 1))
            for (scroll in listOf(0, 1)) {
                assertFalse(page.hidesAt(Dims.FOOT_BLIND_Y - 1, scroll))
                assertEquals(blurs, page.hidesAt(Dims.FOOT_BLIND_Y, scroll))
            }
        }
    }

    /** After a finger drag the key lands on what the rider sees, and the rule holds there too. */
    @Test
    fun aKeyAfterADragLandsAndShowsTheEnd() {
        val rig = Rig("list" to { list(blurs = true) })
        rig.open("list", ring = true)
        rig.walk(DOWN)
        rig.send(ShellEvent.PageDrag(-200))
        assertEquals(200, rig.last.frame.scroll)
        assertEquals("a row in the middle stays", listOf("a2" to 200), rig.walk(DOWN))
    }
}

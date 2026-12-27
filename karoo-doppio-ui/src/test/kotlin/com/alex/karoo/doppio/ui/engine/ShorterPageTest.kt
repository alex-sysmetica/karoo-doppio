package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.Key.BACK
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.StopId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * A page that got shorter while the rider was on the page above it, as Home does once its card
 * about night mode has done its work: on the way back it ends where it ends now, with no empty
 * ground under it (KE-176).
 */
class ShorterPageTest {
    /** With the card the page scrolls to 396, without it to 276. */
    private fun rig() = Rig(
        "home" to {
            repeat(5) { k ->
                stop("r$k", 200.0 + 100 * k) { Outcome(go = Place("settings")) }
            }
            val card = "seen" !in ctx.store.flags
            if (card) {
                stop("card", 700.0, h = 100.0) {
                    it.store.flags += "seen"
                    Outcome(focus = StopId("r4"), go = Place("settings"))
                }
            }
            stop("news", if (card) 1000.0 else 880.0)
        },
        "settings" to {
            stop("night", 100.0) { it.store.flags += "seen"; null }
        },
    )

    /** Home at its end, a finger drag down. */
    private fun atTheEnd(): Rig = rig().open("home").also {
        it.send(ShellEvent.PageDrag(-5000))
        assertEquals(end(it), it.top.scroll)
    }

    private fun end(rig: Rig) = rig.last.frame.screen.contentHeight - 800

    @Test
    fun aCardThatIsGoneLeavesNoEmptyGround() {
        val rig = atTheEnd()
        val before = rig.top.scroll
        rig.send(ShellEvent.Tap(StopId("card")))
        assertEquals("settings", rig.screen)
        rig.press(BACK)
        assertEquals("home", rig.screen)
        assertEquals(end(rig), rig.top.scroll)
        assertEquals("the card and its gap", 120, before - rig.top.scroll)
        assertEquals("r4", rig.focus)
        assertEquals("the way back builds the page once more only", 2, rig.builds.size)
    }

    /** The switch on the page above has the same effect without the card. */
    @Test
    fun soDoesAPageMadeShorterFromThePageAbove() {
        val rig = atTheEnd()
        rig.send(ShellEvent.Tap(StopId("r4")))
        rig.send(ShellEvent.Tap(StopId("night")))
        rig.send(ShellEvent.TapBack)
        assertEquals("home", rig.screen)
        assertEquals(end(rig), rig.top.scroll)
    }

    @Test
    fun aPageThatDidNotChangeStaysWhereItWas() {
        val rig = rig().open("home")
        rig.send(ShellEvent.PageDrag(-130))
        rig.send(ShellEvent.Tap(StopId("r4")))
        rig.press(BACK)
        assertEquals(130, rig.top.scroll)
        assertFalse(rig.state.ring)
    }
}

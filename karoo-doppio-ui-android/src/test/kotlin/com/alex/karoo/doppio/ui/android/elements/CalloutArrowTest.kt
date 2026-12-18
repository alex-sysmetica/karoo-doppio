package com.alex.karoo.doppio.ui.android.elements

import com.alex.karoo.doppio.ui.Callout
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The callout's arrow inks inside the design's arrow advance (KE-37): `CalloutView` draws it on
 * the middle of its mark box at the edge, and the texts keep [Callout.ARROW_ROOM] from that edge.
 */
class CalloutArrowTest {
    @Test
    fun theArrowsInkEndsBeforeTheAdvance() {
        val slot = MarkSlot.CALLOUT
        val inkEnd = slot.box / 2 + slot.ink / 2
        assertTrue("ink to $inkEnd px", inkEnd <= Callout.ARROW_ADVANCE)
        assertTrue("a gap of ${Callout.ARROW_ROOM - inkEnd} px", Callout.ARROW_ROOM - inkEnd >= 10)
    }
}

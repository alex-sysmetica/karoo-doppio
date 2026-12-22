package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.PageLink
import com.alex.karoo.doppio.app.TapTarget
import com.alex.karoo.doppio.app.core.model.Slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** A ride field asks Android for its tap's intent once per target, not once per frame. */
class LastMadeTest {
    private val asked = mutableListOf<TapTarget>()
    private val intents = LastMade<TapTarget, Any> { target ->
        asked += target
        Any()
    }

    @Test
    fun theSameTargetIsMadeOnce() {
        val first = intents.of(TapTarget(PageLink.BLEND, Slot(1), "60x15"))
        // Each frame builds its target anew.
        repeat(3) { assertSame(first, intents.of(TapTarget(PageLink.BLEND, Slot(1), "60x15"))) }
        assertEquals(1, asked.size)
    }

    /** The rider changes On tap, and changes it back. */
    @Test
    fun anotherTargetIsMadeAnew() {
        val blend = TapTarget(PageLink.BLEND, Slot(1), "60x15")
        val fields = TapTarget(PageLink.FIELDS, Slot(1))
        for (target in listOf(blend, fields, fields, blend)) intents.of(target)
        assertEquals(listOf(blend, fields, blend), asked)
    }
}

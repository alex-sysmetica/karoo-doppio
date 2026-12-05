package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.shell.gen.ProtoDims
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Test

/** The kit cannot see the design's screen sizes, so it keeps copies of the four it needs. */
class ProtoDimsCopyTest {
    @Test
    fun theKitsCopiesEqualTheDesignsSizes() {
        assertEquals(ProtoDims.W, Dims.SCREEN_W)
        assertEquals(ProtoDims.H, Dims.SCREEN_H)
        assertEquals(ProtoDims.PILL_Y, Dims.PILL_Y)
        assertEquals(ProtoDims.BOTTOM, Dims.BOTTOM)
    }
}

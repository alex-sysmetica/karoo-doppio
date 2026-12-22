package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.field.Align
import com.alex.karoo.doppio.app.core.field.ViewInfo
import io.hammerhead.karooext.models.ViewConfig
import org.junit.Assert.assertEquals
import org.junit.Test

/** The Karoo's words about one cell, each in its own place. */
class ViewInfoTest {
    @Test
    fun eachNumberAndEachAlignmentKeepsItsPlace() {
        val aligns = mapOf(
            ViewConfig.Alignment.LEFT to Align.LEFT,
            ViewConfig.Alignment.CENTER to Align.CENTER,
            ViewConfig.Alignment.RIGHT to Align.RIGHT,
        )
        for ((alignment, align) in aligns) for (on in listOf(false, true)) {
            val config = ViewConfig(
                gridSize = 30 to 15,
                viewSize = 238 to 142,
                textSize = 44,
                alignment = alignment,
                boundariesEnabled = on,
                preview = !on,
            )
            val info = ViewInfo(
                w = 238,
                h = 142,
                textSizeSp = 44,
                gridW = 30,
                gridH = 15,
                boundaries = on,
                align = align,
                preview = !on,
            )
            assertEquals(info, viewInfo(config))
        }
    }
}

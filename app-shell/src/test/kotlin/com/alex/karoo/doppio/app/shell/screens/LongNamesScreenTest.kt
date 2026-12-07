package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `setup2` against every fixture line of it, its probe answers included: the screen asks the
 * field exactly the questions the line holds, or the replayed probe throws. Then what no line
 * holds: the variant of the options, the pair's padding and the Next pill.
 */
class LongNamesScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.SETUP2)
        println("setup2: $lines fixture lines equal")
    }

    @Test
    fun theOptionsShowTheirSampleAndShortenComesFirst() = eachLine(ScreenId.SETUP2) { line, f ->
        val options = f.elements.filterIsInstance<Option>()
        assertEquals(listOf("n1", "n0"), options.map { it.id.id })
        assertTrue(options.all { it.variant == OptionVariant.SAMPLE && it.sample.isNotEmpty() })
        assertEquals(line.probe.shownName.size, options.size)
    }

    @Test
    fun theExampleIsAStillPairWithItsPadding() = eachLine(ScreenId.SETUP2) { _, frame ->
        val pair = frame.element("pv") as FieldPair
        assertEquals(12, pair.pad)
        assertNull(pair.loop)
        frame.assertNext(MarkIds.NEXT)
    }
}

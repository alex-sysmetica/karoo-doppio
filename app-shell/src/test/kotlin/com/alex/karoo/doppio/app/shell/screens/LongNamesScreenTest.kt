package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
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
 * holds: the variant of the options, one question per option, the pair's padding and the Next
 * pill.
 */
class LongNamesScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.SETUP2)
        println("setup2: $lines fixture lines equal")
    }

    @Test
    fun theOptionsShowTheirSampleAndShortenComesFirst() = eachLine(ScreenId.SETUP2) { _, f ->
        val options = f.elements.filterIsInstance<Option>()
        assertEquals(listOf("n1", "n0"), options.map { it.id.id })
        assertTrue(options.all { it.variant == OptionVariant.SAMPLE && it.sample.isNotEmpty() })
    }

    /** One question to the field per option, for that option's Long names beside two icons. */
    @Test
    fun eachOptionAsksTheFieldOnce() = eachLine(ScreenId.SETUP2) { line, _ ->
        val ctx = line.ctx()
        val asked = mutableListOf<Pair<LongNames, Int>>()
        val counting = object : FieldProbe by ctx.fieldProbe {
            override fun shownName(
                name: FieldName,
                icons: Int,
                longNames: LongNames,
                cellKey: String,
            ): List<String> {
                asked += longNames to icons
                return ctx.fieldProbe.shownName(name, icons, longNames, cellKey)
            }
        }
        LongNamesScreen.build(ctx.with(fieldProbe = counting))
        assertEquals(listOf(LongNames.SHORTEN to 2, LongNames.WRAP to 2), asked)
    }

    @Test
    fun theExampleIsAStillPairWithItsPadding() = eachLine(ScreenId.SETUP2) { _, frame ->
        val pair = frame.element("pv") as FieldPair
        assertEquals(12, pair.pad)
        assertNull(pair.loop)
        frame.assertNext(MarkIds.NEXT)
    }
}

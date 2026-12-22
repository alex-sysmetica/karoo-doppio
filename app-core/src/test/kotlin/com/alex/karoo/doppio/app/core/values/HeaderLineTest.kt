package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.field.FakeMetrics
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldFixtures
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Header's Secondary line on the drawn field, whatever Long names holds (KE-163): Above name draws
 * another field than Below name, and a stored Karoo (Wrap) draws the field Shorten draws.
 */
class HeaderLineTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val content = FieldContent.Values(
        name = FieldName("AVERAGE SPEED", listOf("AVG SPEED", "AVG SPD")),
        icons = listOf(IconIds.SPEED),
        main = MainText.Text("27.8", live = true),
        second = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true),
        nameProbe = null,
    )

    private fun plan(cell: String, line: Line, names: LongNames) = engine.plan(
        FieldSpec(
            cell = engine.cell(cell),
            content = content,
            style = FieldAssembler.style(
                StyleSettings(layout = Layout.HEADER, secondaryLine = line, longNames = names),
                AppSettings(),
            ),
            env = FieldEnv(cardsOff = false),
        ),
    )

    @Test
    fun aboveNameMovesTheSecondValueWhateverLongNamesHolds() {
        for (cell in listOf("238x126", "238x148", "478x148")) {
            val above = plan(cell, Line.ABOVE, LongNames.SHORTEN)
            assertNotEquals(cell, plan(cell, Line.BELOW, LongNames.SHORTEN), above)
            assertEquals(cell, above, plan(cell, Line.ABOVE, LongNames.WRAP))
        }
    }
}

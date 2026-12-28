package com.alex.karoo.doppio.app.shell.record

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.RowSign
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/** A recording holds a specialty field whole: a line that lost a part could never tell. */
class ShotJsonTest {
    private fun card(name: String, text: String) = FieldContent.Values(
        FieldName(name, emptyList()), listOf(IconId("speed")), MainText.Text(text, live = false),
        second = null,
    )

    private val cards = FieldContent.Cards(
        listOf(card("SPEED", "27.8"), card("HR", "142"), card("CADENCE", "88")),
    )

    @Test
    fun aSpecialtyFieldReadsAsItWasWritten() {
        val style = FieldAssembler.specialStyle(StyleSettings(), AppSettings())
        assertNotNull(style.inRows)
        val palette = PaletteSpec(
            Theme.DARK, ColourId("blueberry"), Highlight.entries.last(), ZoneColours.entries.last(),
            ZoneTint.entries.last(), MainTone.entries.last(),
        )
        val shot = FieldShot(cards, style, palette)
        val shots = listOf(
            shot,
            shot.copy(content = cards.copy(meters = setOf(0, 2), focus = 1), card = 1),
        ) + RowSign.Look.entries.map { look ->
            shot.copy(content = cards.copy(sign = RowSign("TRIO", look)))
        }
        for (one in shots) assertEquals(one, ShotJson.read(ShotJson.write(one)))
    }
}

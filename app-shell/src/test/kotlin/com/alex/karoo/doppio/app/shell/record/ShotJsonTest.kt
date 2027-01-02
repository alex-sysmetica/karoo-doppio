package com.alex.karoo.doppio.app.shell.record

import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Ground
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.RowSign
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.TapIcon
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.TapSign
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneBar
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneSpot
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private val palette = PaletteSpec(
        Theme.DARK, ColourId("blueberry"), Highlight.entries.last(), ZoneColours.entries.last(),
        ZoneTint.entries.last(), MainTone.entries.last(), lastZones = false,
    )

    @Test
    fun aSpecialtyFieldReadsAsItWasWritten() {
        val style = FieldAssembler.specialStyle(StyleSettings(), AppSettings())
        assertNotNull(style.inRows)
        val shot = FieldShot(cards, style, palette)
        val shots = listOf(
            shot,
            shot.copy(content = cards.copy(focus = 1), card = 1),
            // The room beside a zone bar (KE-206).
            shot.copy(content = card("HR", "142").copy(widest = "000")),
        ) + RowSign.Look.entries.map { look ->
            shot.copy(content = cards.copy(sign = RowSign("TRIO", look)))
        }
        for (one in shots) assertEquals(one, ShotJson.read(ShotJson.write(one)))
    }

    /** A field with a zone bar and its settings (KE-206). What the engine starts with is no key. */
    @Test
    fun aZoneBarReadsAsItWasWritten() {
        val chips = FieldAssembler.style(StyleSettings(), AppSettings())
            .copy(zoneBar = false, averageBar = true, barOneColour = true)
        val style = chips.copy(
            zoneBar = true, zoneNumber = false, averageBar = false, over1000 = true,
            barOneColour = false, zoneMain = true, secondIcon = false, zonesAlike = true,
            averageTitle = AverageTitle.BAR_BELOW, averageAsName = true,
        )
        val plain = FieldShot(card("HR", "142"), chips, palette)
        val spot = ZoneSpot(3, 9)
        val missing = Second.Missing(IconId("hr_heart"), zone = true, zones = false)
        val shots = listOf(
            ZoneBar(ZoneKind.HR, 5, spot, ZoneSpot(2, 0)), ZoneBar(ZoneKind.POWER, 7, null, null),
        ).map { FieldShot(card("HR", "142").copy(widest = "000", bar = it), style, palette) } +
            FieldShot(card("HR", "142").copy(second = missing), style, palette) + plain
        for (one in shots) assertEquals(one, ShotJson.read(ShotJson.write(one)))
        val written = ShotJson.write(plain).toString()
        val keys = listOf(
            "widest", "bar", "zones", "zoneBar", "zoneNumber", "averageBar", "over1000",
            "barOneColour", "zoneMain", "secondIcon", "zonesAlike",
            "averageTitle", "averageAsName",
        )
        for (key in keys) assertFalse(key, "\"$key\"" in written)
    }

    /** The icon of a tap with its sign (KE-216). One without a sign is written as before. */
    @Test
    fun aTapIconReadsAsItWasWritten() {
        val style = FieldAssembler.style(StyleSettings(), AppSettings())
        for (sign in TapSign.entries) {
            val icon = TapIcon(TapMark.VIDEO, TapIconColour.COLOUR, sign)
            val shot = FieldShot(card("HR", "142"), style, palette, tapIcon = icon)
            val written = ShotJson.write(shot)
            assertEquals(shot, ShotJson.read(written))
            assertEquals(sign != TapSign.NONE, "tapSign" in written)
        }
    }

    /** The colours of a field in a drawer (KE-230). On a page nothing is written about it. */
    @Test
    fun theGroundOfAFieldReadsAsItWasWritten() {
        val style = FieldAssembler.style(StyleSettings(), AppSettings())
        for (ground in Ground.entries) {
            val shot = FieldShot(card("HR", "142"), style, palette.copy(ground = ground))
            val written = ShotJson.write(shot)
            assertEquals(shot, ShotJson.read(written))
            assertEquals(ground != Ground.PAGE, "\"ground\"" in written.toString())
        }
    }
}

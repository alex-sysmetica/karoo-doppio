package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.DemoField
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldExtra
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.NameProbe
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNameIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** An example field of the app draws what its row says, also where no catalogue value stands. */
class DemoContentTest {
    private val speed = DemoField(
        label = FieldNameIds.SPEED,
        main = ValueIds.SPEED,
        second = ValueIds.AVERAGE_SPEED,
        icons = listOf(IconIds.SPEED),
        secondIcon = IconIds.AC_AVG_TIPS_SPEED,
        mainText = "31.0",
        secondText = "22.0",
        zone = null,
        extra = null,
    )

    /** The texts are the row's own, not the catalogue's samples (27.8 and 21.5). */
    @Test
    fun anExampleShowsItsOwnLabelIconsAndTexts() {
        assertEquals(
            FieldContent.Values(
                name = FieldName("Name Of speed", listOf("Short speed")),
                icons = listOf(IconIds.SPEED),
                main = MainText.Text("31.0", live = true),
                second = Second.Text("22.0", IconIds.AC_AVG_TIPS_SPEED, live = true),
                nameProbe = NameProbe("31.0", "22.0"),
                mainRoom = "00.0",
            ),
            demo(speed),
        )
    }

    /** The label names the field, also where its main value has another name. */
    @Test
    fun anExampleHasTheNameOfItsLabel() {
        val lap = demo(speed.copy(label = FieldNameIds.LAP_AVG_SPEED))
        assertEquals("Name Of ${FieldNameIds.LAP_AVG_SPEED.value}", lap.name.full)
    }

    @Test
    fun anExampleWithoutASecondTextIsASingleShot() {
        val single = demo(speed.copy(second = null, secondIcon = null, secondText = null))
        assertEquals(null, single.second)
        assertEquals(NameProbe("31.0", null), single.nameProbe)
        assertEquals(null, single.mainRoom)
    }

    @Test
    fun aZoneDrawsAsAZoneSampleOfItsSecondValue() {
        val power = speed.copy(
            second = ValueIds.POWER_ZONE, secondIcon = IconIds.BOLT, secondText = null, zone = 5,
        )
        val none = assembleCtx(ZoneCounts(hr = 0, power = 0))
        assertEquals(
            Second.Zone(5, 7, ZoneKind.POWER, "zOnE", IconIds.BOLT, live = true),
            demo(power, none).second,
        )
        assertEquals(NameProbe("31.0", "zOnE 5"), demo(power, none).nameProbe)
        assertEquals("a text beside it", demo(power), demo(power.copy(secondText = "Z5")))
        val hr = power.copy(second = ValueIds.HR_ZONE, secondIcon = IconIds.HR_HEART, zone = 3)
        assertEquals(
            Second.Zone(3, 5, ZoneKind.HR, "zOnE", IconIds.HR_HEART, live = true),
            demo(hr, none).second,
        )
    }

    /** Under a Zone look (KE-206) an example is as a Blend: a tenth, and room for a bar. */
    @Test
    fun aZoneOfAnExampleFollowsTheZoneLook() {
        val hr = speed.copy(
            main = ValueIds.HEART_RATE, second = ValueIds.HR_ZONE, secondIcon = IconIds.HR_HEART,
            mainText = "171", secondText = null, zone = 4,
        )
        val seen = ZoneLook.entries.associateWith { look ->
            val values = FieldAssembler.demo(hr, assembleCtx(), look) as FieldContent.Values
            (values.second as Second.Zone).tenth to values.widest
        }
        assertEquals(
            mapOf(
                ZoneLook.TEXT to (null to null), ZoneLook.TENTHS to (9 to null),
                ZoneLook.BAR to (9 to "000"),
            ),
            seen,
        )
        val pair = FieldAssembler.demo(speed, assembleCtx(), ZoneLook.BAR) as FieldContent.Values
        assertEquals(demo(speed), pair)
    }

    /** A zone without a zone value has no count. The table is wrong, and its tests show it. */
    @Test
    fun aZoneWithoutAZoneValueIsAnError() {
        for (second in listOf(null, ValueIds.AVERAGE_SPEED)) {
            val error = assertThrows(IllegalArgumentException::class.java) {
                demo(speed.copy(second = second, zone = 3))
            }
            assertTrue("${error.message}", error.message.orEmpty().contains("speed"))
        }
    }

    /** The wind and the max heart rate examples are no catalogue values. */
    @Test
    fun anExampleNeedsNoCatalogueValue() {
        val wind = DemoField(
            label = FieldNameIds.WIND,
            main = null,
            second = null,
            icons = listOf(IconIds.WIND),
            secondIcon = IconIds.WIND,
            mainText = "18",
            secondText = "-2",
            zone = null,
            extra = FieldExtra.WindDial(200.0),
        )
        assertEquals(
            FieldContent.Values(
                name = FieldName("Name Of wind", listOf("Short wind")),
                icons = listOf(IconIds.WIND),
                main = MainText.Text("18", live = true),
                second = Second.Text("-2", IconIds.WIND, live = true),
                nameProbe = NameProbe("18", "-2"),
            ),
            demo(wind),
        )
        val maxHr = demo(speed.copy(second = null, secondIcon = IconIds.MAX_HR, secondText = "176"))
        assertEquals(Second.Text("176", IconIds.MAX_HR, live = true), maxHr.second)
        val bare = demo(wind.copy(icons = emptyList(), secondIcon = null, secondText = null))
        assertEquals(emptyList<Any>(), bare.icons)
    }

    @Test
    fun theTextsOfAnExampleDoNotFollowTheClockSetting() {
        val sunset = speed.copy(main = ValueIds.SUNSET, mainText = "19:42")
        assertEquals(
            MainText.Text("19:42", live = true),
            demo(sunset, assembleCtx(clock24h = false)).main,
        )
    }

    private fun demo(d: DemoField, ctx: AssembleCtx = assembleCtx()): FieldContent.Values =
        FieldAssembler.demo(d, ctx) as FieldContent.Values
}

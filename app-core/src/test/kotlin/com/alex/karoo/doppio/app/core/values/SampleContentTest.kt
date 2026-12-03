package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.HouseBlendTable
import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.NameProbe
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A field with samples in place of readings, as the previews draw it. */
class SampleContentTest {
    private val eta = row(ValueIds.TIME_OF_ARRIVAL).secondIcon

    /** ETA has one sample in the picker and others in its blends. */
    @Test
    fun aHouseBlendShowsItsOwnSamples() {
        val blend = FieldConfig(ValueIds.DISTANCE_TO_DESTINATION, ValueIds.TIME_OF_ARRIVAL)
        assertEquals(Second.Text("11:12", eta, live = true), sampleOf(blend).second)
        val reversed = FieldConfig(ValueIds.TIME_OF_ARRIVAL, ValueIds.DISTANCE_TO_DESTINATION)
        assertEquals(MainText.Text("11:04", live = true), sampleOf(reversed).main)
        val other = FieldConfig(ValueIds.SPEED, ValueIds.TIME_OF_ARRIVAL)
        assertEquals(Second.Text("11:04", eta, live = true), sampleOf(other).second)
    }

    @Test
    fun everyHouseBlendShowsItsTwoSamples() {
        for (blend in shipped.blends) {
            val where = "${blend.main.value} with ${blend.second.value}"
            val values = sampleOf(FieldConfig(blend.main, blend.second))
            val main = (blend.mainSample as Sample.Text).text
            assertEquals(where, MainText.Text(main, live = true), values.main)
            val icon = row(blend.second).secondIcon
            when (val sample = blend.secondSample) {
                is Sample.Text ->
                    assertEquals(where, Second.Text(sample.text, icon, live = true), values.second)
                is Sample.Zone -> assertEquals(where, sample.n, (values.second as Second.Zone).n)
            }
        }
    }

    /** In the shipped blends the main sample is the catalogue's. It need not be. */
    @Test
    fun aHouseBlendMayHaveAMainSampleOfItsOwn() {
        val blend = shipped.blends.first().copy(mainSample = Sample.Text("99.9"))
        val table = object : HouseBlendTable {
            override val rows = listOf(blend)
        }
        val ctx = assembleCtx(catalogue = TableCatalogue(ValueTableGen, GroupTableGen, table))
        val values = sampleOf(FieldConfig(blend.main, blend.second), ctx)
        assertEquals(MainText.Text("99.9", live = true), values.main)
    }

    /** The name does not move between a preview and the ride, so the probe is the catalogue's. */
    @Test
    fun theNameProbeHoldsTheCatalogueSamplesAlsoInABlend() {
        val blend = FieldConfig(ValueIds.DISTANCE_TO_DESTINATION, ValueIds.TIME_OF_ARRIVAL)
        val probe = NameProbe(main = "18.3", second = "11:04")
        assertEquals(probe, sampleOf(blend).nameProbe)
        assertEquals(probe, contentOf(blend, Reading.Live(1.0), Reading.Live(1.0)).nameProbe)
    }

    @Test
    fun aZoneSampleCountsInFiveOrSevenZonesWhateverTheProfileHas() {
        for (zones in listOf(ZoneCounts(0, 0), ZoneCounts(1, 1), ZoneCounts(9, 9))) {
            val ctx = assembleCtx(zones)
            assertEquals(
                "$zones",
                Second.Zone(2, 5, ZoneKind.HR, "zOnE", IconIds.HR_HEART, live = true),
                sampleOf(FieldConfig(ValueIds.SPEED, ValueIds.HR_ZONE), ctx).second,
            )
            assertEquals(
                "$zones",
                Second.Zone(3, 7, ZoneKind.POWER, "zOnE", IconIds.BOLT, live = true),
                sampleOf(FieldConfig(ValueIds.SPEED, ValueIds.POWER_ZONE), ctx).second,
            )
        }
    }

    /** LAP TIME is a duration that reads as a time of day: it never turns. */
    @Test
    fun aClockSampleFollowsTheTwelveHourSetting() {
        val ctx = assembleCtx(clock24h = false)
        val pair = FieldConfig(ValueIds.SUNSET, ValueIds.ELAPSED_TIME_LAP)
        assertEquals(MainText.Text("7:42", live = true), sampleOf(pair, ctx).main)
        val lapIcon = row(ValueIds.ELAPSED_TIME_LAP).secondIcon
        assertEquals(Second.Text("14:05", lapIcon, live = true), sampleOf(pair, ctx).second)
        assertEquals(MainText.Text("19:42", live = true), sampleOf(pair).main)
        val second = FieldConfig(ValueIds.SPEED, ValueIds.SUNSET)
        val sunset = row(ValueIds.SUNSET).secondIcon
        assertEquals(Second.Text("7:42", sunset, live = true), sampleOf(second, ctx).second)
    }

    @Test
    fun theClockSamplesOfAHouseBlendFollowTheTwelveHourSetting() {
        val blend = FieldConfig(ValueIds.SUNSET, ValueIds.TIME_OF_ARRIVAL)
        val evening = sampleOf(blend)
        assertEquals(MainText.Text("19:42", live = true), evening.main)
        assertEquals(Second.Text("18:51", eta, live = true), evening.second)
        val twelve = sampleOf(blend, assembleCtx(clock24h = false))
        assertEquals(MainText.Text("7:42", live = true), twelve.main)
        assertEquals(Second.Text("6:51", eta, live = true), twelve.second)
    }

    /** So a name does not depend on the clock setting either. */
    @Test
    fun theNameProbeHoldsTheSamplesAsTheCatalogueWritesThem() {
        val pair = FieldConfig(ValueIds.SUNSET, ValueIds.TIME_OF_ARRIVAL)
        val probe = NameProbe(main = "19:42", second = "11:04")
        val ctx = assembleCtx(clock24h = false)
        assertEquals(probe, sampleOf(pair, ctx).nameProbe)
        assertEquals(probe, contentOf(pair, null, null, ctx).nameProbe)
    }

    /** Every value of the picker draws in a preview, with its own icons. */
    @Test
    fun everyValueHasAPreviewInEveryRoleItMayFill() {
        for (def in shipped.values) {
            val where = def.id.value
            val second = sampleOf(FieldConfig(ValueIds.SPEED, def.id)).second
            assertTrue(where, second is Second.Text || second is Second.Zone)
            val main = sampleOf(FieldConfig(def.id))
            assertNull(where, main.second)
            assertEquals(where, def.icons, main.icons)
            if (def.role == Role.SECOND_ONLY) {
                assertEquals(where, MainText.Dashes, main.main)
            } else {
                assertTrue(where, main.main is MainText.Text)
            }
        }
    }
}

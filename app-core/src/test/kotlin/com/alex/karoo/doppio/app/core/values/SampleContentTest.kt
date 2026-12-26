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
import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.ValueId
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
            // Two durations share a unit: twoDurationsOfAHouseBlendShareTheirUnit has them.
            if (blend.mainSample is Sample.Duration && blend.secondSample is Sample.Duration) {
                continue
            }
            val main = when (val sample = blend.mainSample) {
                is Sample.Text -> sample.text
                is Sample.Duration -> Formatter.durationText(sample.seconds)
                is Sample.Zone -> error("$where: a zone is no main value")
            }
            assertEquals(where, MainText.Text(main, live = true), values.main)
            val icon = row(blend.second).secondIcon
            when (val sample = blend.secondSample) {
                is Sample.Text ->
                    assertEquals(where, Second.Text(sample.text, icon, live = true), values.second)
                is Sample.Duration -> {
                    val text = Formatter.durationText(sample.seconds)
                    assertEquals(where, Second.Text(text, icon, live = true), values.second)
                }
                is Sample.Zone -> assertEquals(where, sample.n, (values.second as Second.Zone).n)
            }
        }
    }

    /** Every house blend of two durations, as its preview draws it. */
    @Test
    fun twoDurationsOfAHouseBlendShareTheirUnit() {
        val shown = shipped.blends
            .filter { it.mainSample is Sample.Duration && it.secondSample is Sample.Duration }
            .map { textsOf(it.main, it.second) }
        val expected = listOf(
            "TIME_TO_POI 21:00 | TIME_TO_DESTINATION 48:00",
            "ELAPSED_TIME_LAP 0:14 | ELAPSED_TIME 1:52",
            "ELAPSED_TIME_LAP 14:05 | ELAPSED_TIME_LAST_LAP 14:31",
            "RIDE_TIME 2:04 | TIME_TO_DESTINATION 0:48",
            "RIDE_TIME 2:04 | PAUSED_TIME 0:12",
            "AUTO_TIME_TO_SUN 2:51 | TIME_TO_DESTINATION 0:48",
            "TIME_TO_DESTINATION 0:48 | BATTERY_LEFT 6:20",
        )
        assertEquals(expected, shown)
    }

    /** A pair of the rider's own has the catalogue's samples, under the same rule. */
    @Test
    fun twoDurationsOfTheRidersOwnPairShareTheirUnitToo() {
        assertEquals(
            "TIME_TO_TOP 0:04 | TIME_TO_SUNSET 2:51",
            textsOf(ValueIds.DOPPIO_TIME_TO_TOP, ValueIds.TIME_TO_SUNSET),
        )
        assertEquals(
            "PAUSED_TIME 12:00 | TIME_TO_POI 21:00",
            textsOf(ValueIds.PAUSED_TIME, ValueIds.DOPPIO_TIME_TO_POI),
        )
        // Beside something that is no duration a value keeps its own form.
        assertEquals(
            "TIME_TO_DESTINATION 48:00 | SUNSET 19:42",
            textsOf(ValueIds.TIME_TO_DESTINATION, ValueIds.SUNSET),
        )
    }

    private fun textsOf(main: ValueId, second: ValueId): String {
        val values = sampleOf(FieldConfig(main, second))
        fun name(id: ValueId) = id.value.removePrefix("doppio:")
        return "${name(main)} ${(values.main as MainText.Text).text} | " +
            "${name(second)} ${(values.second as Second.Text).text}"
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
        val blend = FieldConfig(ValueIds.TIME_OF_ARRIVAL, ValueIds.DOPPIO_AUTO_SUN)
        val sunset = row(ValueIds.SUNSET).secondIcon
        val evening = sampleOf(blend)
        assertEquals(MainText.Text("18:51", live = true), evening.main)
        assertEquals(Second.Text("19:42", sunset, live = true), evening.second)
        val twelve = sampleOf(blend, assembleCtx(clock24h = false))
        assertEquals(MainText.Text("6:51", live = true), twelve.main)
        assertEquals(Second.Text("7:42", sunset, live = true), twelve.second)
    }

    /** So a name does not depend on the clock setting either. */
    @Test
    fun theNameProbeHoldsTheSamplesAsTheCatalogueWritesThem() {
        val pair = FieldConfig(ValueIds.TIME_OF_ARRIVAL, ValueIds.SUNSET)
        val probe = NameProbe(main = "11:04", second = "19:42")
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

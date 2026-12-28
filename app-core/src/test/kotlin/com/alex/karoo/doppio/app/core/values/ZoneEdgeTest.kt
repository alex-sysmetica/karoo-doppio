package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.ZoneDetail
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Test

/** A live zone against the zones of the rider's profile: more than seven, one, none. */
class ZoneEdgeTest {
    @Test
    fun aProfileMayHaveMoreThanSevenZones() {
        assertEquals(hr(9, of = 9), second(ValueIds.HR_ZONE, 9, ZoneCounts(hr = 9, power = 7)))
        val power = second(ValueIds.POWER_ZONE, 8, ZoneCounts(hr = 5, power = 9))
        assertEquals(power(8, of = 9), power)
    }

    @Test
    fun withOneZoneEveryNumberIsThatZone() {
        val one = ZoneCounts(hr = 1, power = 1)
        for (n in listOf(0, 1, 2, 7)) {
            assertEquals("raw $n", hr(1, of = 1), second(ValueIds.HR_ZONE, n, one))
        }
    }

    @Test
    fun aNumberOutsideTheZonesIsTheNearestZone() {
        val zones = ZoneCounts(hr = 5, power = 7)
        for (n in listOf(-1, 0, 1)) {
            assertEquals("raw $n", hr(1, of = 5), second(ValueIds.HR_ZONE, n, zones))
        }
        for (n in listOf(5, 6, 99)) {
            assertEquals("raw $n", hr(5, of = 5), second(ValueIds.HR_ZONE, n, zones))
        }
        assertEquals(power(7, of = 7), second(ValueIds.POWER_ZONE, 8, zones))
    }

    /** Each kind counts in its own zones; without any the chip to come counts in a sample's. */
    @Test
    fun withoutZonesInTheProfileAZoneIsMissing() {
        val noHr = ZoneCounts(hr = 0, power = 7)
        assertEquals(missing(hr(1, of = 5)), second(ValueIds.HR_ZONE, 2, noHr))
        assertEquals(power(2, of = 7), second(ValueIds.POWER_ZONE, 2, noHr))
        val noPower = ZoneCounts(hr = 5, power = 0)
        assertEquals(missing(power(1, of = 7)), second(ValueIds.POWER_ZONE, 2, noPower))
        assertEquals(hr(2, of = 5), second(ValueIds.HR_ZONE, 2, noPower))
    }

    @Test
    fun aHeldZoneFollowsTheProfileToo() {
        val held = Reading.Held(Reading.Live(6.0), Reading.Searching, untilMs = 1)
        val pair = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val now = contentOf(pair, Reading.Live(142.0), held, assembleCtx(ZoneCounts(5, 7)))
        assertEquals(Second.Held(hr(5, of = 5)), now.second)
        val none = contentOf(pair, Reading.Live(142.0), held, assembleCtx(ZoneCounts(0, 7)))
        assertEquals(missing(hr(1, of = 5)), none.second)
    }

    private fun second(id: ValueId, raw: Int, zones: ZoneCounts): Second? =
        second(id, raw.toDouble(), zones, ZoneDetail.NONE)

    private fun second(id: ValueId, raw: Double, zones: ZoneCounts, detail: ZoneDetail): Second? =
        contentOf(
            FieldConfig(ValueIds.SPEED, id, zoneDetail = detail),
            Reading.Live(7.0),
            Reading.Live(raw),
            assembleCtx(zones),
        ).second

    /** The tenth is there with Tenths and Both alone, and the number is the same with all four. */
    @Test
    fun theZoneDetailOfTheBlendAddsTheTenth() {
        val zones = ZoneCounts(hr = 5, power = 7)
        for (detail in ZoneDetail.entries) {
            val tenth = 9.takeIf { detail == ZoneDetail.TENTHS || detail == ZoneDetail.BOTH }
            assertEquals(
                "$detail",
                hr(2, of = 5).copy(tenth = tenth),
                second(ValueIds.HR_ZONE, 2.97, zones, detail),
            )
            assertEquals(
                "$detail",
                power(4, of = 7).copy(tenth = tenth?.let { 0 }),
                second(ValueIds.POWER_ZONE, 4.0, zones, detail),
            )
        }
    }

    /** Under the first zone it is that zone's start, over the last one that zone's end. */
    @Test
    fun aTenthOutsideTheZonesIsTheNearestEnd() {
        val zones = ZoneCounts(hr = 5, power = 7)
        val cases = mapOf(
            0.0 to (1 to 0), 0.7 to (1 to 0), 1.0 to (1 to 0), 5.4 to (5 to 4),
            5.99 to (5 to 9), 6.0 to (5 to 9), 8.2 to (5 to 9),
        )
        for ((raw, shown) in cases) {
            val expected = hr(shown.first, of = 5).copy(tenth = shown.second)
            assertEquals("$raw", expected, second(ValueIds.HR_ZONE, raw, zones, ZoneDetail.TENTHS))
        }
    }

    /** The room kept for a zone to come is that of the chip with its tenth. */
    @Test
    fun aMissingZoneHasTheTenthOfTheChipToCome() {
        val pair = FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE, zoneDetail = ZoneDetail.TENTHS)
        val ctx = assembleCtx(ZoneCounts(hr = 5, power = 6))
        val now = contentOf(pair, Reading.Live(142.0), Reading.Searching, ctx)
        assertEquals(missing(power(1, of = 6).copy(tenth = 0)), now.second)
        val held = Reading.Held(Reading.Live(3.25), Reading.Searching, untilMs = 1)
        val last = contentOf(pair, Reading.Live(142.0), held, ctx)
        assertEquals(Second.Held(power(3, of = 6).copy(tenth = 2)), last.second)
    }

    /** The field keeps the room of the chip in the rider's own zones (KE-155). */
    @Test
    fun aMissingZoneHasTheChipOfTheRidersZones() {
        val pair = FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE)
        for (reading in listOf(Reading.Searching, Reading.NoSensor)) {
            val ctx = assembleCtx(ZoneCounts(hr = 5, power = 6))
            val now = contentOf(pair, Reading.Live(142.0), reading, ctx)
            assertEquals(missing(power(1, of = 6)), now.second)
        }
    }

    private fun missing(chip: Second.Zone) = Second.Missing(chip.icon, zone = true, chip = chip)

    private fun hr(n: Int, of: Int): Second.Zone =
        Second.Zone(n, of, ZoneKind.HR, "zOnE", IconIds.HR_HEART, live = true)

    private fun power(n: Int, of: Int): Second.Zone =
        Second.Zone(n, of, ZoneKind.POWER, "zOnE", IconIds.BOLT, live = true)
}

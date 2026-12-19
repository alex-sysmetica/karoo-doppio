package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.ValueId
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

    /** Each kind counts in its own zones. */
    @Test
    fun withoutZonesInTheProfileAZoneIsMissing() {
        val noHr = ZoneCounts(hr = 0, power = 7)
        assertEquals(Second.Missing(IconIds.HR_HEART, zone = true), second(ValueIds.HR_ZONE, 2, noHr))
        assertEquals(power(2, of = 7), second(ValueIds.POWER_ZONE, 2, noHr))
        val noPower = ZoneCounts(hr = 5, power = 0)
        assertEquals(Second.Missing(IconIds.BOLT, zone = true), second(ValueIds.POWER_ZONE, 2, noPower))
        assertEquals(hr(2, of = 5), second(ValueIds.HR_ZONE, 2, noPower))
    }

    @Test
    fun aHeldZoneFollowsTheProfileToo() {
        val held = Reading.Held(Reading.Live(6.0), Reading.Searching, untilMs = 1)
        val pair = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val now = contentOf(pair, Reading.Live(142.0), held, assembleCtx(ZoneCounts(5, 7)))
        assertEquals(Second.Held(hr(5, of = 5)), now.second)
        val none = contentOf(pair, Reading.Live(142.0), held, assembleCtx(ZoneCounts(0, 7)))
        assertEquals(Second.Missing(IconIds.HR_HEART, zone = true), none.second)
    }

    private fun second(id: ValueId, raw: Int, zones: ZoneCounts): Second? = contentOf(
        FieldConfig(ValueIds.SPEED, id),
        Reading.Live(7.0),
        Reading.Live(raw.toDouble()),
        assembleCtx(zones),
    ).second

    private fun hr(n: Int, of: Int): Second =
        Second.Zone(n, of, ZoneKind.HR, "zOnE", IconIds.HR_HEART, live = true)

    private fun power(n: Int, of: Int): Second =
        Second.Zone(n, of, ZoneKind.POWER, "zOnE", IconIds.BOLT, live = true)
}

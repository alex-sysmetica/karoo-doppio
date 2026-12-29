package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    /**
     * Each kind counts in its own zones; without any the chip to come counts in a sample's, and
     * the field knows that none will come: no empty bar waits for one (KE-206).
     */
    @Test
    fun withoutZonesInTheProfileAZoneIsMissing() {
        val noHr = ZoneCounts(hr = 0, power = 7)
        assertEquals(missing(hr(1, of = 5), zones = false), second(ValueIds.HR_ZONE, 2, noHr))
        assertEquals(power(2, of = 7), second(ValueIds.POWER_ZONE, 2, noHr))
        val noPower = ZoneCounts(hr = 5, power = 0)
        val none = missing(power(1, of = 7), zones = false)
        assertEquals(none, second(ValueIds.POWER_ZONE, 2, noPower))
        assertEquals(hr(2, of = 5), second(ValueIds.HR_ZONE, 2, noPower))
    }

    /** A profile without a threshold can have zones that are all 0: no bar waits for one either. */
    @Test
    fun zonesThatAreAllZeroAreNone() {
        val pair = FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE)
        val limits = ZoneLimits(hr = LIMITS.hr, power = List(7) { 0..0 })
        for ((of, zones) in listOf(limits to false, LIMITS to true, null to true)) {
            val ctx = assembleCtx(limits = of)
            val now = contentOf(pair, Reading.Live(142.0), Reading.Searching, ctx)
            assertEquals("$of", zones, (now.second as Second.Missing).zones)
        }
    }

    @Test
    fun aHeldZoneFollowsTheProfileToo() {
        val held = Reading.Held(Reading.Live(6.0), Reading.Searching, untilMs = 1)
        val pair = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val now = contentOf(pair, Reading.Live(142.0), held, assembleCtx(ZoneCounts(5, 7)))
        assertEquals(Second.Held(hr(5, of = 5)), now.second)
        val none = contentOf(pair, Reading.Live(142.0), held, assembleCtx(ZoneCounts(0, 7)))
        assertEquals(missing(hr(1, of = 5), zones = false), none.second)
    }

    private fun second(id: ValueId, raw: Int, zones: ZoneCounts): Second? =
        second(id, raw.toDouble(), zones, ZoneLook.TEXT)

    private fun second(id: ValueId, raw: Double, zones: ZoneCounts, look: ZoneLook): Second? =
        contentOf(
            FieldConfig(ValueIds.SPEED, id),
            Reading.Live(7.0),
            Reading.Live(raw),
            assembleCtx(zones),
            look = look,
        ).second

    /**
     * The tenth is there where the field shows it, as a digit or as how full the bar is, and not
     * under Text, where each one would send the same picture again. The number is the same.
     */
    @Test
    fun everyZoneLookButTextHasTheTenth() {
        val zones = ZoneCounts(hr = 5, power = 7)
        for (look in ZoneLook.entries) {
            val tenth = 9.takeIf { look != ZoneLook.TEXT }
            assertEquals(
                "$look",
                hr(2, of = 5).copy(tenth = tenth),
                second(ValueIds.HR_ZONE, 2.97, zones, look),
            )
            assertEquals(
                "$look",
                power(4, of = 7).copy(tenth = tenth?.let { 0 }),
                second(ValueIds.POWER_ZONE, 4.0, zones, look),
            )
        }
    }

    /** A field in Text is the same at every heart beat inside a zone: no frame says so twice. */
    @Test
    fun underTextAZoneIsTheSameFromItsStartToItsEnd() {
        val zones = ZoneCounts(hr = 5, power = 7)
        for (look in ZoneLook.entries) {
            val seen = listOf(3.0, 3.31, 3.62, 3.9)
                .map { second(ValueIds.HR_ZONE, it, zones, look) }
            assertEquals("$look", if (look == ZoneLook.TEXT) 1 else 4, seen.distinct().size)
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
            assertEquals("$raw", expected, second(ValueIds.HR_ZONE, raw, zones, ZoneLook.TENTHS))
        }
    }

    /** The room kept for a zone to come is that of what comes, with its tenth or without. */
    @Test
    fun aMissingZoneHasTheTenthOfTheChipToCome() {
        val pair = FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE)
        val ctx = assembleCtx(ZoneCounts(hr = 5, power = 6))
        for (look in ZoneLook.entries) {
            val tenth = 0.takeIf { look != ZoneLook.TEXT }
            val now = contentOf(pair, Reading.Live(142.0), Reading.Searching, ctx, look = look)
            assertEquals("$look", missing(power(1, of = 6).copy(tenth = tenth)), now.second)
            val held = Reading.Held(Reading.Live(3.25), Reading.Searching, untilMs = 1)
            val last = contentOf(pair, Reading.Live(142.0), held, ctx, look = look)
            val chip = power(3, of = 6).copy(tenth = tenth?.let { 2 })
            assertEquals("$look", Second.Held(chip), last.second)
        }
    }

    /**
     * Beside a zone bar the main says how wide it can get, live, without a number and as a sample,
     * so the bar has its place from the first frame on (KE-206). No other field needs it.
     */
    @Test
    fun onlyBesideAZoneBarTheMainSaysHowWideItCanGet() {
        val power = FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE)
        val readings = listOf(
            Reading.Live(84.0) to Reading.Live(1.2), Reading.Live(1084.0) to Reading.Live(7.4),
            Reading.NoSensor to Reading.NoSensor, null to null,
        )
        for ((main, second) in readings) for (zones in listOf(ZoneCounts(5, 7), ZoneCounts(0, 0))) {
            fun widest(look: ZoneLook, config: FieldConfig = power) =
                contentOf(config, main, second, assembleCtx(zones), look = look).widest
            assertEquals("$main", "0000", widest(ZoneLook.BAR))
            assertNull(widest(ZoneLook.TENTHS))
            assertNull(widest(ZoneLook.TEXT))
            assertNull(widest(ZoneLook.BAR, power.copy(second = ValueIds.AVERAGE_POWER)))
            assertNull(widest(ZoneLook.BAR, power.copy(second = null)))
        }
        val rate = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        assertEquals("000", sampleOf(rate, look = ZoneLook.BAR).widest)
        assertNull(sampleOf(rate).widest)
        val feet = UnitPrefs(UnitSystem.IMPERIAL, UnitSystem.IMPERIAL)
        val height = FieldConfig(ValueIds.PRESSURE_ELEVATION_CORRECTION, ValueIds.HR_ZONE)
        assertEquals("0000", sampleOf(height, look = ZoneLook.BAR).widest)
        assertEquals("00000", sampleOf(height, assembleCtx(units = feet), ZoneLook.BAR).widest)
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

    private fun missing(chip: Second.Zone, zones: Boolean = true) =
        Second.Missing(chip.icon, zone = true, chip = chip, zones = zones)

    private fun hr(n: Int, of: Int): Second.Zone =
        Second.Zone(n, of, ZoneKind.HR, "zOnE", IconIds.HR_HEART, live = true)

    private fun power(n: Int, of: Int): Second.Zone =
        Second.Zone(n, of, ZoneKind.POWER, "zOnE", IconIds.BOLT, live = true)
}

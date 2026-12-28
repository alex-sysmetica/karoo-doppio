package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneSpot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a number stands in made-up zones (KE-206). */
class ZoneRuleTest {
    private val hr = listOf(0..119, 120..149, 150..164, 165..179, 180..199)

    /** From the start of a zone to the start of the next, so there is no step between the two. */
    @Test
    fun theWayThroughAZoneEndsWhereTheNextOneStarts() {
        assertEquals(0.0, ZoneRule.through(120, hr), 0.0)
        assertEquals(0.5, ZoneRule.through(135, hr), 0.0)
        assertEquals(29 / 30.0, ZoneRule.through(149, hr), 1e-9)
        assertEquals(1.0, ZoneRule.through(230, hr), 0.0)
        assertEquals(0.0, ZoneRule.through(-5, hr), 0.0)
        assertEquals("a zone of nothing", 0.0, ZoneRule.through(7, listOf(7..6)), 0.0)
    }

    @Test
    fun aZoneStartsAtItsLowestNumberAndEndsAtItsHighest() {
        for ((i, zone) in hr.withIndex()) {
            assertEquals(ZoneSpot(i + 1, 0), ZoneRule.spot(zone.first, hr))
            assertEquals(ZoneSpot(i + 1, 9), ZoneRule.spot(zone.last, hr))
        }
        assertEquals(ZoneSpot(2, 5), ZoneRule.spot(135, hr))
        assertEquals(ZoneSpot(2, 4), ZoneRule.spot(134, hr))
    }

    /** The Karoo's own zone is the number of the zone and a share of it, 0.9 at most. */
    @Test
    fun everyNumberStandsWhereTheKaroosOwnZoneDoes() {
        for ((i, zone) in hr.withIndex()) for (shown in zone) {
            val share = (shown - zone.first).toDouble() / (zone.last - zone.first)
            val tenth = (minOf(0.9, share) * 10 + 1e-6).toInt()
            assertEquals("$shown", ZoneSpot(i + 1, tenth), ZoneRule.spot(shown, hr))
        }
    }

    @Test
    fun aNumberOutsideTheZonesIsAtTheNearestEnd() {
        assertEquals(ZoneSpot(5, 10), ZoneRule.spot(200, hr))
        assertEquals(ZoneSpot(5, 10), ZoneRule.spot(Int.MAX_VALUE, hr))
        assertEquals(ZoneSpot(1, 0), ZoneRule.spot(-5, hr))
        val late = listOf(60..119, 120..149)
        assertEquals(ZoneSpot(1, 0), ZoneRule.spot(0, late))
    }

    /** Zones that share a limit, and zones with numbers between them. */
    @Test
    fun aSharedLimitIsTheUpperZonesAndAGapTheLowerZones() {
        assertEquals(ZoneSpot(2, 0), ZoneRule.spot(100, listOf(0..100, 100..200)))
        val gap = listOf(0..100, 150..200)
        assertEquals(ZoneSpot(1, 9), ZoneRule.spot(120, gap))
        assertEquals(ZoneSpot(2, 0), ZoneRule.spot(150, gap))
    }

    @Test
    fun aLastZoneWithoutAnEndIsNeverFull() {
        val open = listOf(0..149, 150..Int.MAX_VALUE)
        assertEquals(ZoneSpot(2, 0), ZoneRule.spot(400, open))
    }

    @Test
    fun aZoneOfOneNumberIsAtItsStart() {
        val zones = listOf(0..99, 100..100, 101..200)
        assertEquals(ZoneSpot(2, 0), ZoneRule.spot(100, zones))
    }

    @Test
    fun zonesThatSayNothingAreNotUsable() {
        assertTrue(ZoneRule.usable(hr))
        assertTrue(ZoneRule.usable(listOf(0..100)))
        assertFalse(ZoneRule.usable(emptyList()))
        assertFalse(ZoneRule.usable(List(5) { 0..0 }))
        assertFalse(ZoneRule.usable(listOf(0..100, 90..80, 85..120)))
    }

    @Test
    fun limitsAreCountedAndNeverPrinted() {
        val limits = ZoneLimits(hr, listOf(0..150, 151..200))
        assertEquals("ZoneLimits(hr=5, power=2)", limits.toString())
        assertEquals(hr, limits.of(ZoneKind.HR))
        assertEquals(2, limits.of(ZoneKind.POWER).size)
        val units = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)
        val profile = ProfileSnapshot(units, ZoneCounts(hr = 5, power = 2), limits)
        val numbers = (hr + limits.power).flatMap { listOf(it.first, it.last) }.filter { it > 9 }
        for (number in numbers) assertFalse("$number", "$number" in profile.toString())
    }
}
